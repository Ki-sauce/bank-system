package com.bank.bankingservice.client;

import com.bank.bankingservice.exception.IdentityServiceUnavailableException;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class IdentityClient {

    private final RestClient restClient;

    public IdentityClient(
            RestClient identityRestClient
    ) {
        this.restClient = identityRestClient;
    }

    public boolean userExists(Long userId) {

        try {

            Boolean response =
                    restClient.get()
                            .uri(
                                    "/users/{id}/exists",
                                    userId
                            )
                            .retrieve()
                            .body(Boolean.class);

            return Boolean.TRUE.equals(response);

        } catch (RestClientException ex) {

            throw new IdentityServiceUnavailableException();
        }
    }
}