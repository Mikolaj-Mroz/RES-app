INSERT INTO chargers (id, code, name, location, power_kw, connector_type) VALUES
    ('11111111-1111-4111-8111-111111111101', 'CHG-01', 'EcoFast North Bay #1', 'London Canary Wharf, Level B1', 150, 'CCS2'),
    ('11111111-1111-4111-8111-111111111102', 'CHG-02', 'EcoFast North Bay #2', 'London Canary Wharf, Level B1', 50,  'CCS2'),
    ('11111111-1111-4111-8111-111111111103', 'CHG-03', 'GreenPoint City West', 'Manchester Spinningfields, P2', 22,  'Type 2'),
    ('11111111-1111-4111-8111-111111111104', 'CHG-04', 'SolarHub South Deck',  'Bristol Harbourside, Zone A',   150, 'CCS2')
ON CONFLICT (code) DO NOTHING;
