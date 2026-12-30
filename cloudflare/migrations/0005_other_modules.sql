INSERT INTO course_modules (course_id, position, title)
WITH n(m) AS (VALUES (1),(2),(3),(4),(5),(6))
SELECT c.id, n.m,
  'Module ' || n.m || ': ' || CASE WHEN n.m = 3 THEN 'Digital literacy' ELSE 'Units to be added' END
FROM courses c JOIN n
  ON n.m <= CASE c.duration WHEN 'Artisan' THEN 2 WHEN 'Certificate' THEN 5 WHEN 'Diploma' THEN 6 ELSE 0 END
WHERE c.title NOT LIKE 'ICT%';
