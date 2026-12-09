CREATE UNIQUE INDEX users_username_unique_idx
ON users (LOWER(username));

CREATE UNIQUE INDEX users_email_unique_idx
ON users (LOWER(email));