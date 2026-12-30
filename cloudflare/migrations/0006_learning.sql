ALTER TABLE course_modules ADD COLUMN notes TEXT NOT NULL DEFAULT '';
CREATE TABLE module_registrations (user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  course_id INTEGER NOT NULL REFERENCES courses(id) ON DELETE CASCADE, module_no INTEGER NOT NULL,
  created_at TEXT DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (user_id, course_id, module_no));
