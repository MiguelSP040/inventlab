CREATE TABLE categories (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    active BOOLEAN NOT NULL,
    CONSTRAINT uk_categories_name UNIQUE (name)
);

CREATE TABLE laboratories (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    location VARCHAR(200) NOT NULL,
    active BOOLEAN NOT NULL,
    CONSTRAINT uk_laboratories_name UNIQUE (name)
);
