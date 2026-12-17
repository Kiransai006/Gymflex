-- Reference data. Coordinates are approximate city centres.
-- Only Bhimavaram is enabled; administrators enable the rest at runtime.
INSERT INTO states (code, name) VALUES ('AP', 'Andhra Pradesh'), ('TG', 'Telangana');

INSERT INTO districts (state_id, name)
SELECT s.id, d.name FROM (VALUES
    ('AP','West Godavari'), ('AP','NTR'), ('AP','Visakhapatnam'), ('AP','East Godavari'),
    ('AP','Eluru'), ('AP','Kakinada'), ('AP','Guntur'), ('AP','Tirupati'),
    ('TG','Hyderabad'), ('TG','Warangal'), ('TG','Khammam'), ('TG','Karimnagar')
) AS d(code, name) JOIN states s ON s.code = d.code;

INSERT INTO cities (district_id, slug, name_en, name_te, latitude, longitude, enabled, is_default)
SELECT d.id, c.slug, c.en, c.te, c.lat, c.lon, c.enabled, c.dflt FROM (VALUES
    ('West Godavari','bhimavaram','Bhimavaram','భీమవరం',16.5449,81.5212,TRUE,TRUE),
    ('NTR','vijayawada','Vijayawada','విజయవాడ',16.5062,80.6480,FALSE,FALSE),
    ('Visakhapatnam','visakhapatnam','Visakhapatnam','విశాఖపట్నం',17.6868,83.2185,FALSE,FALSE),
    ('East Godavari','rajahmundry','Rajahmundry','రాజమండ్రి',17.0005,81.8040,FALSE,FALSE),
    ('Eluru','eluru','Eluru','ఏలూరు',16.7107,81.0952,FALSE,FALSE),
    ('Kakinada','kakinada','Kakinada','కాకినాడ',16.9891,82.2475,FALSE,FALSE),
    ('Guntur','guntur','Guntur','గుంటూరు',16.3067,80.4365,FALSE,FALSE),
    ('Tirupati','tirupati','Tirupati','తిరుపతి',13.6288,79.4192,FALSE,FALSE),
    ('Hyderabad','hyderabad','Hyderabad','హైదరాబాద్',17.3850,78.4867,FALSE,FALSE),
    ('Warangal','warangal','Warangal','వరంగల్',17.9689,79.5941,FALSE,FALSE),
    ('Khammam','khammam','Khammam','ఖమ్మం',17.2473,80.1514,FALSE,FALSE),
    ('Karimnagar','karimnagar','Karimnagar','కరీంనగర్',18.4386,79.1288,FALSE,FALSE)
) AS c(district, slug, en, te, lat, lon, enabled, dflt)
JOIN districts d ON d.name = c.district;

INSERT INTO postal_codes (city_id, pin)
SELECT id, p.pin FROM cities, (VALUES ('534201'), ('534202')) AS p(pin) WHERE slug = 'bhimavaram';
