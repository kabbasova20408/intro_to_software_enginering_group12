
-- ==========================================
-- CINEMATCH DATABASE - INITIAL SCHEMA
-- Migration: V1
-- ==========================================


-- 1. USERS
CREATE TABLE users (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    username VARCHAR(50) NOT NULL,
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,

    role VARCHAR(20) NOT NULL DEFAULT 'USER'
        CHECK (role IN ('USER', 'ADMIN')),

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX uq_users_email_lower
    ON users (LOWER(email));

CREATE UNIQUE INDEX uq_users_username_lower
    ON users (LOWER(username));


-- 2. MOVIES
CREATE TABLE movies (
    id INTEGER PRIMARY KEY,

    title VARCHAR(500) NOT NULL,
    original_title VARCHAR(500),

    overview TEXT,
    tagline TEXT,

    release_date DATE,
    year INTEGER,

    runtime INTEGER CHECK (runtime IS NULL OR runtime >= 0),

    vote_average NUMERIC(5,2),
    vote_count INTEGER,
    popularity NUMERIC(12,4),

    original_language VARCHAR(10),

    budget BIGINT,
    revenue BIGINT,

    homepage TEXT,
    status VARCHAR(100)
);

CREATE INDEX idx_movies_title
    ON movies (LOWER(title));

CREATE INDEX idx_movies_year
    ON movies (year);


-- 3. GENRES
CREATE TABLE genres (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE
);

-- 4. MOVIE_GENRES
CREATE TABLE movie_genres (
    movie_id INTEGER NOT NULL REFERENCES movies(id)
        ON DELETE CASCADE,

    genre_id BIGINT NOT NULL REFERENCES genres(id)
        ON DELETE CASCADE,

    PRIMARY KEY (movie_id, genre_id)
);

CREATE INDEX idx_movie_genres_genre
    ON movie_genres (genre_id);


-- 5. KEYWORDS
CREATE TABLE keywords (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name VARCHAR(255) NOT NULL UNIQUE
);

-- 6. MOVIE_KEYWORDS
CREATE TABLE movie_keywords (
    movie_id INTEGER NOT NULL REFERENCES movies(id)
        ON DELETE CASCADE,

    keyword_id BIGINT NOT NULL REFERENCES keywords(id)
        ON DELETE CASCADE,

    PRIMARY KEY (movie_id, keyword_id)
);

CREATE INDEX idx_movie_keywords_keyword
    ON movie_keywords (keyword_id);


-- 7. USER_RATINGS
CREATE TABLE user_ratings (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    user_id BIGINT NOT NULL REFERENCES users(id)
        ON DELETE CASCADE,

    movie_id INTEGER NOT NULL REFERENCES movies(id)
        ON DELETE CASCADE,

    score SMALLINT NOT NULL CHECK (score BETWEEN 1 AND 5),

    comment VARCHAR(500),

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_user_movie_rating
        UNIQUE (user_id, movie_id)
);

CREATE INDEX idx_user_ratings_movie
    ON user_ratings (movie_id);


-- 8. MOVIE_LISTS
CREATE TABLE movie_lists (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    user_id BIGINT NOT NULL REFERENCES users(id)
        ON DELETE CASCADE,

    name VARCHAR(100) NOT NULL,

    list_type VARCHAR(20) NOT NULL
        CHECK (list_type IN (
            'WATCHED',
            'LIKED',
            'WATCH_LATER',
            'CUSTOM'
        )),

    is_public BOOLEAN NOT NULL DEFAULT FALSE,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Only one of each predefined list per user.
CREATE UNIQUE INDEX uq_predefined_user_lists
    ON movie_lists (user_id, list_type)
    WHERE list_type <> 'CUSTOM';

-- Custom list names must be unique per user, ignoring case.
CREATE UNIQUE INDEX uq_custom_user_list_names
    ON movie_lists (user_id, LOWER(name))
    WHERE list_type = 'CUSTOM';


-- 9. LIST_MOVIES
CREATE TABLE list_movies (
    list_id BIGINT NOT NULL REFERENCES movie_lists(id)
        ON DELETE CASCADE,

    movie_id INTEGER NOT NULL REFERENCES movies(id)
        ON DELETE CASCADE,

    added_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (list_id, movie_id)
);

CREATE INDEX idx_list_movies_movie
    ON list_movies (movie_id);


-- 10. USER_FOLLOWS
CREATE TABLE user_follows (
    follower_id BIGINT NOT NULL REFERENCES users(id)
        ON DELETE CASCADE,

    followed_id BIGINT NOT NULL REFERENCES users(id)
        ON DELETE CASCADE,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (follower_id, followed_id),

    CHECK (follower_id <> followed_id)
);

CREATE INDEX idx_user_follows_followed
    ON user_follows (followed_id);


-- 11. REFRESH_TOKENS
CREATE TABLE refresh_tokens (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    user_id BIGINT NOT NULL REFERENCES users(id)
        ON DELETE CASCADE,

    token_hash VARCHAR(64) NOT NULL UNIQUE,

    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_refresh_tokens_user
    ON refresh_tokens (user_id);

CREATE INDEX idx_refresh_tokens_expiry
    ON refresh_tokens (expires_at);
