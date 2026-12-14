-- Classroom marketplace: every company, description and price below is fictional.
CREATE TABLE legal_company (
    id varchar(64) PRIMARY KEY,
    name varchar(80) NOT NULL,
    initials varchar(3) NOT NULL,
    city varchar(80) NOT NULL,
    description varchar(500) NOT NULL
);

CREATE TABLE legal_service (
    id varchar(64) PRIMARY KEY,
    company_id varchar(64) NOT NULL REFERENCES legal_company(id),
    title varchar(80) NOT NULL,
    category varchar(32) NOT NULL,
    description varchar(1000) NOT NULL,
    price_from integer NOT NULL CHECK (price_from >= 0),
    format varchar(16) NOT NULL CHECK (format IN ('ONLINE', 'OFFICE', 'BOTH')),
    duration varchar(80) NOT NULL,
    included_items text NOT NULL,
    published boolean NOT NULL DEFAULT true,
    display_order integer NOT NULL
);

ALTER TABLE appointment ADD COLUMN legal_service_id varchar(64) REFERENCES legal_service(id);
CREATE INDEX appointment_legal_service_idx ON appointment(legal_service_id);

INSERT INTO legal_company (id, name, initials, city, description) VALUES
('adilet', 'Adilet Bureau', 'AB', 'Алматы', 'Учебная компания: консультации для малого бизнеса и предпринимателей.'),
('qadam', 'Qadam Legal', 'QL', 'Алматы', 'Учебная компания: договоры, трудовые вопросы и понятные следующие шаги.'),
('orda', 'Orda Partners', 'OP', 'Астана', 'Учебная компания: сопровождение гражданских споров и вопросов недвижимости.'),
('senim', 'Senim Law', 'SL', 'Алматы', 'Учебная компания: внимательный разбор семейных и личных правовых вопросов.');

INSERT INTO legal_service (id, company_id, title, category, description, price_from, format, duration, included_items, display_order) VALUES
('business-consultation', 'adilet', 'Консультация для бизнеса', 'business',
 'Разберите правовой вопрос перед запуском компании или следующим шагом в бизнесе.', 12000, 'BOTH', '45 минут',
 'Первичный разбор вопроса|Обсуждение возможных действий|Список следующих шагов', 1),
('contract-review', 'qadam', 'Проверка договора', 'contracts',
 'Узнайте, какие пункты договора требуют внимания, прежде чем поставить подпись.', 18000, 'ONLINE', 'До 2 рабочих дней',
 'Обзор структуры договора|Перечень спорных условий|Рекомендации по формулировкам', 2),
('claim-preparation', 'orda', 'Подготовка претензии', 'disputes',
 'Обсудите спорную ситуацию и подготовку досудебного обращения с юридической компанией.', 25000, 'ONLINE', 'До 3 рабочих дней',
 'Первичная консультация|План досудебного обращения|Обсуждение структуры претензии', 3),
('family-consultation', 'senim', 'Семейная консультация', 'family',
 'Спокойно обсудите семейный вопрос и возможный порядок дальнейших действий.', 10000, 'BOTH', '45 минут',
 'Разбор вашего вопроса|Обзор возможных вариантов|План дальнейшего обращения', 4),
('employment-consultation', 'qadam', 'Трудовые вопросы', 'employment',
 'Разберите условия трудового договора, рабочую ситуацию или порядок урегулирования спора.', 14000, 'ONLINE', '60 минут',
 'Первичный разбор ситуации|Обсуждение условий договора|Рекомендации по следующим шагам', 5),
('property-consultation', 'orda', 'Сделки с недвижимостью', 'property',
 'Подготовьтесь к разговору о покупке, аренде или оформлении недвижимости.', 30000, 'OFFICE', '60 минут',
 'Первичная консультация по сделке|Обзор этапов оформления|Список вопросов для проверки', 6);
