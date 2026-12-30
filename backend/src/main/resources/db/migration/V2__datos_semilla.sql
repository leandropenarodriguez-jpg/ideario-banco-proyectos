INSERT INTO roles (name)
VALUES
    ('ADMINISTRADOR'),
    ('ESTUDIANTE'),
    ('PROFESOR');

INSERT INTO categories (name)
VALUES
    ('Ingeniería y Tecnología'),
    ('Ciencias de la Salud'),
    ('Ciencias Sociales'),
    ('Ciencias Agropecuarias'),
    ('Educación'),
    ('Medio Ambiente');

INSERT INTO project_types (name)
VALUES
    ('investigación'),
    ('innovación'),
    ('institucional'),
    ('emprendimiento'),
    ('aula');

INSERT INTO departments (name, dane_code)
VALUES
    ('Atlántico', '08'),
    ('Cesar', '20'),
    ('La Guajira', '44'),
    ('Magdalena', '47');

WITH municipality_seed (department_dane_code, dane_code, name, latitude, longitude) AS (
    VALUES
        ('08', '08001', 'Barranquilla', 10.977904, -74.815601),
        ('20', '20001', 'Valledupar', 10.460462, -73.259385),
        ('44', '44001', 'Riohacha', 11.528588, -72.911795),
        ('47', '47001', 'Santa Marta', 11.204682, -74.199825)
)
INSERT INTO municipalities (department_id, dane_code, name, latitude, longitude)
SELECT department.id, seed.dane_code, seed.name, seed.latitude, seed.longitude
FROM municipality_seed seed
JOIN departments department ON department.dane_code = seed.department_dane_code;
