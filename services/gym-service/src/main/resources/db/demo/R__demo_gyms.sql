-- DEVELOPMENT ONLY. Loaded when FLYWAY_LOCATIONS includes classpath:db/demo.
-- All listings are fictional: no real businesses, addresses, phone numbers or ratings.
INSERT INTO gyms (id, owner_id, city_id, name, description, address_line, pin, latitude, longitude,
                  hourly_price, capacity, open_time, close_time, status, demo)
SELECT ('00000000-0000-0000-0000-' || lpad(g.n::text, 12, '0'))::uuid,
       '00000000-0000-0000-0000-0000000000b1'::uuid,
       c.id, g.name, 'Demonstration listing with fictional details, for development and testing only.',
       'Demo address ' || g.n || ', Bhimavaram (not a real location)', g.pin,
       c.latitude + g.dlat, c.longitude + g.dlon, g.price, g.cap, g.open_t::time, g.close_t::time, 'APPROVED', TRUE
FROM (VALUES
    (1,'Demo Iron Yard','534201', 0.0040, 0.0030, 79.00, 20,'05:00','22:00'),
    (2,'Demo Pulse Studio','534201',-0.0035, 0.0060, 99.00, 15,'06:00','21:00'),
    (3,'Demo Lime Fitness','534201', 0.0080,-0.0045,129.00, 30,'05:00','23:00'),
    (4,'Demo Budget Barbell','534202',-0.0100,-0.0070, 49.00, 12,'06:00','20:00'),
    (5,'Demo Women First Fitness','534201', 0.0020,-0.0080, 89.00, 10,'06:00','19:00'),
    (6,'Demo Cross Forge','534202', 0.0120, 0.0090,149.00, 14,'05:00','21:00'),
    (7,'Demo Cardio Hub','534201',-0.0060,-0.0015, 69.00, 25,'05:00','22:00'),
    (8,'Demo Elite Performance','534201', 0.0010, 0.0100,199.00,  8,'07:00','21:00'),
    (9,'Demo Neighbourhood Gym','534202',-0.0140, 0.0040, 59.00, 18,'05:00','21:00'),
    (10,'Demo Functional Lab','534201', 0.0065, 0.0055,119.00, 16,'06:00','22:00')
) AS g(n, name, pin, dlat, dlon, price, cap, open_t, close_t)
CROSS JOIN cities c WHERE c.slug = 'bhimavaram'
ON CONFLICT (id) DO NOTHING;

INSERT INTO gym_facilities (gym_id, facility)
SELECT ('00000000-0000-0000-0000-' || lpad(m.n::text, 12, '0'))::uuid, trim(f)
FROM (VALUES
    (1,'WEIGHT_TRAINING,DRINKING_WATER,LOCKERS,PARKING'),
    (2,'CARDIO,AIR_CONDITIONING,SHOWERS,CHANGING_ROOMS,DRINKING_WATER'),
    (3,'WEIGHT_TRAINING,CARDIO,PERSONAL_TRAINING,AIR_CONDITIONING,PARKING,SHOWERS,LOCKERS'),
    (4,'WEIGHT_TRAINING,DRINKING_WATER'),
    (5,'CARDIO,WOMEN_ONLY_SESSIONS,CHANGING_ROOMS,LOCKERS,AIR_CONDITIONING,DRINKING_WATER'),
    (6,'CROSSFIT,FUNCTIONAL_TRAINING,PERSONAL_TRAINING,SHOWERS'),
    (7,'CARDIO,AIR_CONDITIONING,DRINKING_WATER,PARKING'),
    (8,'WEIGHT_TRAINING,CARDIO,PERSONAL_TRAINING,AIR_CONDITIONING,SHOWERS,CHANGING_ROOMS,LOCKERS,PARKING'),
    (9,'WEIGHT_TRAINING,CARDIO,DRINKING_WATER'),
    (10,'FUNCTIONAL_TRAINING,CROSSFIT,AIR_CONDITIONING,DRINKING_WATER')
) AS m(n, list), unnest(string_to_array(m.list, ',')) AS f
ON CONFLICT DO NOTHING;
