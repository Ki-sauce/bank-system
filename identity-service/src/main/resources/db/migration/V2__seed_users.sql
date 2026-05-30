INSERT INTO users(
    id,
    name,
    email,
    password_hash,
    created_at
)
VALUES
(
    1,
    'Alice',
    'alice@test.com',
    'dummy',
    NOW()
),
(
    2,
    'Bob',
    'bob@test.com',
    'dummy',
    NOW()
);

SELECT setval(
    'users_id_seq',
    (SELECT MAX(id) FROM users)
);