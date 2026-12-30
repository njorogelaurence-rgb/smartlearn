CREATE TABLE file_chunks (file_key TEXT NOT NULL, part INTEGER NOT NULL, data TEXT NOT NULL, PRIMARY KEY (file_key, part));
