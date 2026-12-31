INSERT INTO roles VALUES (3,'system_admin');
ALTER TABLE student_profiles ADD COLUMN course_id INTEGER;
ALTER TABLE student_profiles ADD COLUMN module_no INTEGER;
ALTER TABLE student_profiles ADD COLUMN intake TEXT NOT NULL DEFAULT '';
ALTER TABLE student_profiles ADD COLUMN gender TEXT NOT NULL DEFAULT '';
ALTER TABLE student_profiles ADD COLUMN emergency TEXT NOT NULL DEFAULT '';
CREATE TABLE unit_progress (user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  unit_id INTEGER NOT NULL REFERENCES course_modules(id) ON DELETE CASCADE, done INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (user_id, unit_id));
