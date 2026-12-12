package com.bank.bankingservice;

import com.bank.bankingservice.dto.TransferRequest;
import com.bank.bankingservice.dto.TransferResponse;
import com.bank.bankingservice.exception.IdempotencyConflictException;
import com.bank.bankingservice.exception.InsufficientFundsException;
import com.bank.bankingservice.model.*;
import com.bank.bankingservice.repository.*;
import com.bank.bankingservice.service.TransferService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TransferConcurrencyIntegrationTest extends AbstractPostgresIntegrationTest {

    private static final AtomicLong USER_ID_SEQ = new AtomicLong(10_000L);

    @Autowired private TransferService transferService;
    @Autowired private WalletRepository walletRepository;
    @Autowired private WalletBalanceRepository balanceRepository;
    @Autowired private TransactionRepository transactionRepository;
    @Autowired private LedgerEntryRepository ledgerRepository;

    @Test
    void bidirectionalConcurrentTransfers_noDeadlocksAndExactConservation() throws Exception {
        Long walletA = createFundedWallet(new BigDecimal("1000.00"));
        Long walletB = createFundedWallet(new BigDecimal("1000.00"));

        // 8 concurrent workers (4 A->B, 4 B->A), 5 transfers each = 40 total transfers
        int workers = 8;
        int iterationsPerWorker = 5;
        CountDownLatch ready = new CountDownLatch(workers);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(workers)) {
            for (int w = 0; w < workers; w++) {
                final int workerId = w;
                final boolean aToB = (w % 2 == 0);
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    for (int i = 0; i < iterationsPerWorker; i++) {
                        if (aToB) {
                            transferService.transfer(req(walletA, walletB, "10.00"),
                                    "bidir-ab-" + walletA + "-" + workerId + "-" + i);
                        } else {
                            transferService.transfer(req(walletB, walletA, "5.00"),
                                    "bidir-ba-" + walletB + "-" + workerId + "-" + i);
                        }
                    }
                    return null;
                }));
            }

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            for (Future<?> f : futures) {
                f.get(30, TimeUnit.SECONDS);
            }
        }

        BigDecimal balA = balanceRepository.findById(walletA).orElseThrow().getBalance();
        BigDecimal balB = balanceRepository.findById(walletB).orElseThrow().getBalance();

        // 20 A->B ($10 = $200) and 20 B->A ($5 = $100) => A: 900.00, B: 1100.00
        assertThat(balA).isEqualByComparingTo("900.00");
        assertThat(balB).isEqualByComparingTo("1100.00");
        assertLedgerMatchesProjection(walletA, walletB);
    }

    @Test
    void concurrentIdempotencyStorm_executesOnceAndRejectsPayloadMismatch() throws Exception {
        Long sender = createFundedWallet(new BigDecimal("500.00"));
        Long receiver = createFundedWallet(new BigDecimal("100.00"));
        String sharedKey = "idem-storm-" + UUID.randomUUID();

        int threads = 8;
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<TransferResponse>> futures = new ArrayList<>();
        Set<UUID> txIds = new HashSet<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    return transferService.transfer(req(sender, receiver, "75.00"), sharedKey);
                }));
            }

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            for (Future<TransferResponse> f : futures) {
                TransferResponse resp = f.get(30, TimeUnit.SECONDS);
                txIds.add(resp.getTransactionId());
                assertThat(resp.getAmount()).isEqualByComparingTo("75.00");
                assertThat(resp.getStatus()).isEqualTo("COMPLETED");
            }
        }

        assertThat(txIds).hasSize(1);
        UUID txId = txIds.iterator().next();
        assertThat(ledgerRepository.findByTransactionId(txId)).hasSize(2);
        assertThat(balanceRepository.findById(sender).orElseThrow().getBalance())
                .isEqualByComparingTo("425.00");
        assertThat(balanceRepository.findById(receiver).orElseThrow().getBalance())
                .isEqualByComparingTo("175.00");

        assertThatThrownBy(() ->
                transferService.transfer(req(sender, receiver, "99.00"), sharedKey)
        ).isInstanceOf(IdempotencyConflictException.class);

        assertLedgerMatchesProjection(sender, receiver);
    }

    @Test
    void randomizedConcurrentTransfers_reconcileZeroDriftBetweenLedgerAndProjection() throws Exception {
        List<Long> wallets = List.of(
                createFundedWallet(new BigDecimal("300.00")),
                createFundedWallet(new BigDecimal("300.00")),
                createFundedWallet(new BigDecimal("300.00")),
                createFundedWallet(new BigDecimal("300.00"))
        );

        int workers = 8;
        int opsPerWorker = 6; // 48 randomized transfers across 8 concurrent threads
        CountDownLatch ready = new CountDownLatch(workers);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(workers)) {
            for (int w = 0; w < workers; w++) {
                final long seed = 42L + w;
                futures.add(pool.submit(() -> {
                    Random rng = new Random(seed);
                    ready.countDown();
                    start.await();
                    for (int i = 0; i < opsPerWorker; i++) {
                        int fromIdx = rng.nextInt(wallets.size());
                        int toIdx = (fromIdx + 1 + rng.nextInt(wallets.size() - 1)) % wallets.size();
                        BigDecimal amount = BigDecimal.valueOf((rng.nextInt(15) + 1) * 10L).setScale(2);
                        try {
                            transferService.transfer(
                                    req(wallets.get(fromIdx), wallets.get(toIdx), amount.toPlainString()),
                                    "rand-" + UUID.randomUUID()
                            );
                        } catch (InsufficientFundsException expected) {
                            // Valid domain rejection under contention
                        }
                    }
                    return null;
                }));
            }

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            for (Future<?> f : futures) {
                f.get(30, TimeUnit.SECONDS);
            }
        }

        BigDecimal totalProjection = wallets.stream()
                .map(id -> balanceRepository.findById(id).orElseThrow().getBalance())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(totalProjection).isEqualByComparingTo("1200.00");

        assertLedgerMatchesProjection(wallets.toArray(Long[]::new));
    }

    private Long createFundedWallet(BigDecimal initialBalance) {
        Instant now = Instant.now();
        Wallet wallet = new Wallet();
        wallet.setUserId(USER_ID_SEQ.incrementAndGet());
        wallet.setCreatedAt(now);
        Wallet saved = walletRepository.saveAndFlush(wallet);

        WalletBalance wb = new WalletBalance();
        wb.setWalletId(saved.getId());
        wb.setBalance(initialBalance);
        wb.setUpdatedAt(now);
        balanceRepository.saveAndFlush(wb);

        UUID txId = UUID.randomUUID();
        Transaction deposit = new Transaction();
        deposit.setId(txId);
        deposit.setTransactionType(TransactionType.DEPOSIT);
        deposit.setStatus(TransactionStatus.COMPLETED);
        deposit.setIdempotencyKey("test-deposit-" + txId);
        deposit.setAmount(initialBalance);
        deposit.setRequestHash("test-deposit-" + saved.getId());
        deposit.setCreatedAt(now);
        transactionRepository.saveAndFlush(deposit);

        LedgerEntry credit = new LedgerEntry();
        credit.setTransactionId(txId);
        credit.setWalletId(saved.getId());
        credit.setEntryType(EntryType.CREDIT);
        credit.setAmount(initialBalance);
        credit.setCreatedAt(now);
        ledgerRepository.saveAndFlush(credit);

        return saved.getId();
    }

    private void assertLedgerMatchesProjection(Long... walletIds) {
        List<LedgerEntry> allEntries = ledgerRepository.findAll();
        for (Long walletId : walletIds) {
            BigDecimal ledgerBalance = allEntries.stream()
                .filter(e -> e.getWalletId().equals(walletId))
                .map(e -> e.getEntryType() == EntryType.CREDIT ? e.getAmount() : e.getAmount().negate())
                .reduce(BigDecimal.ZERO, (acc, amount) -> acc.add(amount));

            BigDecimal projectedBalance = balanceRepository.findById(walletId).orElseThrow().getBalance();
            assertThat(projectedBalance)
                    .as("Wallet %d projection must equal ledger sum", walletId)
                    .isEqualByComparingTo(ledgerBalance);
        }
    }

    private TransferRequest req(Long from, Long to, String amount) {
        TransferRequest r = new TransferRequest();
        r.setFromWalletId(from);
        r.setToWalletId(to);
        r.setAmount(new BigDecimal(amount));
        return r;
    }
}