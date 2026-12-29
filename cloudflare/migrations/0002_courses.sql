CREATE TABLE courses (id INTEGER PRIMARY KEY, title TEXT NOT NULL, description TEXT NOT NULL,
  instructor TEXT NOT NULL, duration TEXT NOT NULL,
  created_at TEXT DEFAULT CURRENT_TIMESTAMP, updated_at TEXT DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE course_modules (id INTEGER PRIMARY KEY, course_id INTEGER NOT NULL REFERENCES courses(id) ON DELETE CASCADE,
  position INTEGER NOT NULL, title TEXT NOT NULL, UNIQUE(course_id, position));
CREATE TABLE course_enrolments (user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  course_id INTEGER NOT NULL REFERENCES courses(id) ON DELETE CASCADE,
  created_at TEXT DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (user_id, course_id));
INSERT INTO courses (id,title,description,instructor,duration) VALUES
 (1,'Computer Applications (Sample)','Word processing, spreadsheets and presentations.','To be assigned','3 months'),
 (2,'Networking Basics (Sample)','Network types, devices and IP addressing.','To be assigned','3 months'),
 (3,'Web Development (Sample)','Build pages with HTML, CSS and JavaScript.','To be assigned','4 months');
INSERT INTO course_modules (course_id,position,title) VALUES
 (1,1,'Word processing'),(1,2,'Spreadsheets'),(2,1,'Network devices'),(2,2,'IP addressing'),(3,1,'HTML'),(3,2,'CSS');
