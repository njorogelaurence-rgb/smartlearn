CREATE TABLE alerts (id INTEGER PRIMARY KEY, unit_key TEXT, message TEXT NOT NULL, created_at TEXT DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE alert_seen (user_id INTEGER PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE, last_id INTEGER NOT NULL);
CREATE TRIGGER t_notes AFTER UPDATE OF notes ON course_modules WHEN NEW.notes<>OLD.notes AND NEW.notes<>'' BEGIN
INSERT INTO alerts (unit_key,message) SELECT iif(m.title LIKE '%Digital literacy','DL',CAST(m.id AS TEXT)), '📘 Notes updated: ' || m.title FROM course_modules m WHERE m.id=NEW.id
AND NOT EXISTS (SELECT 1 FROM alerts a WHERE a.unit_key=iif(m.title LIKE '%Digital literacy','DL',CAST(m.id AS TEXT)) AND a.message='📘 Notes updated: ' || m.title AND a.created_at>datetime('now','-10 minutes')) LIMIT 1;
END;
CREATE TRIGGER t_link AFTER UPDATE OF class_link ON course_modules WHEN NEW.class_link<>OLD.class_link AND NEW.class_link<>'' BEGIN
INSERT INTO alerts (unit_key,message) SELECT iif(m.title LIKE '%Digital literacy','DL',CAST(m.id AS TEXT)), '🎥 Online class link posted: ' || m.title FROM course_modules m WHERE m.id=NEW.id
AND NOT EXISTS (SELECT 1 FROM alerts a WHERE a.unit_key=iif(m.title LIKE '%Digital literacy','DL',CAST(m.id AS TEXT)) AND a.message='🎥 Online class link posted: ' || m.title AND a.created_at>datetime('now','-10 minutes')) LIMIT 1;
END;
CREATE TRIGGER t_question AFTER INSERT ON questions BEGIN
INSERT INTO alerts (unit_key,message) SELECT iif(m.title LIKE '%Digital literacy','DL',CAST(m.id AS TEXT)), '📝 New assessment questions: ' || m.title FROM course_modules m WHERE m.id=NEW.unit_id
AND NOT EXISTS (SELECT 1 FROM alerts a WHERE a.unit_key=iif(m.title LIKE '%Digital literacy','DL',CAST(m.id AS TEXT)) AND a.message='📝 New assessment questions: ' || m.title AND a.created_at>datetime('now','-10 minutes')) LIMIT 1;
END;
CREATE TRIGGER t_unlock AFTER UPDATE OF locked ON chapters WHEN NEW.locked=0 AND OLD.locked=1 BEGIN
INSERT INTO alerts (unit_key,message) SELECT NEW.unit_key, '🔓 Chapter unlocked: ' || NEW.title FROM (SELECT 1) WHERE 1
AND NOT EXISTS (SELECT 1 FROM alerts a WHERE a.unit_key=NEW.unit_key AND a.message='🔓 Chapter unlocked: ' || NEW.title AND a.created_at>datetime('now','-10 minutes')) LIMIT 1;
END;
