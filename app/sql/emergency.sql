-- Schema Migration: Emergency Contacts and Numbers Database
-- Tables: dbo.EmergencyContacts, dbo.EmergencyNumbers
-- Re-runnable T-SQL script with IF NOT EXISTS checks for Microsoft SQL Server

-- 1. Create dbo.EmergencyContacts if not exists
IF NOT EXISTS (SELECT * FROM sys.tables WHERE name = 'EmergencyContacts' AND schema_id = SCHEMA_ID('dbo'))
BEGIN
    CREATE TABLE dbo.EmergencyContacts (
        contact_id INT IDENTITY(1,1) PRIMARY KEY,
        agency_name NVARCHAR(120) NOT NULL,
        category NVARCHAR(30) NOT NULL,
        sort_order INT NOT NULL DEFAULT 0,
        is_active BIT NOT NULL DEFAULT 1
    );
END
ELSE
BEGIN
    -- Support migration if a legacy table structure was previously created
    IF COL_LENGTH('dbo.EmergencyContacts', 'agency_name') IS NULL AND COL_LENGTH('dbo.EmergencyContacts', 'name') IS NOT NULL
    BEGIN
        EXEC sp_rename 'dbo.EmergencyContacts.name', 'agency_name', 'COLUMN';
    END
    IF COL_LENGTH('dbo.EmergencyContacts', 'sort_order') IS NULL
    BEGIN
        ALTER TABLE dbo.EmergencyContacts ADD sort_order INT NOT NULL DEFAULT 0;
    END
    IF COL_LENGTH('dbo.EmergencyContacts', 'is_active') IS NULL
    BEGIN
        ALTER TABLE dbo.EmergencyContacts ADD is_active BIT NOT NULL DEFAULT 1;
    END
END
GO

-- 2. Create dbo.EmergencyNumbers if not exists
IF NOT EXISTS (SELECT * FROM sys.tables WHERE name = 'EmergencyNumbers' AND schema_id = SCHEMA_ID('dbo'))
BEGIN
    CREATE TABLE dbo.EmergencyNumbers (
        number_id INT IDENTITY(1,1) PRIMARY KEY,
        contact_id INT NOT NULL,
        phone NVARCHAR(30) NOT NULL,
        label NVARCHAR(30) NULL,
        CONSTRAINT FK_EmergencyNumbers_EmergencyContacts FOREIGN KEY (contact_id)
            REFERENCES dbo.EmergencyContacts(contact_id) ON DELETE CASCADE
    );
END
GO

-- 3. Seed: Empty "Barangay Hotline" category
IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyContacts WHERE agency_name = 'Barangay Hotline')
BEGIN
    INSERT INTO dbo.EmergencyContacts (agency_name, category, sort_order, is_active)
    VALUES ('Barangay Hotline', 'Barangay Hotline', 0, 1);
END

-- 4. Seed: National Emergency Hotline
IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyContacts WHERE agency_name = 'National Emergency Hotline')
BEGIN
    INSERT INTO dbo.EmergencyContacts (agency_name, category, sort_order, is_active)
    VALUES ('National Emergency Hotline', '911', 1, 1);
END
DECLARE @id_neh INT = (SELECT TOP 1 contact_id FROM dbo.EmergencyContacts WHERE agency_name = 'National Emergency Hotline');
IF @id_neh IS NOT NULL AND NOT EXISTS (SELECT 1 FROM dbo.EmergencyNumbers WHERE contact_id = @id_neh AND phone = '911')
BEGIN
    INSERT INTO dbo.EmergencyNumbers (contact_id, phone, label) VALUES (@id_neh, '911', 'Hotline');
END

-- 5. Seed: Lipa CDRRMO (Lipa Rescue)
IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyContacts WHERE agency_name = 'Lipa CDRRMO (Lipa Rescue)')
BEGIN
    INSERT INTO dbo.EmergencyContacts (agency_name, category, sort_order, is_active)
    VALUES ('Lipa CDRRMO (Lipa Rescue)', 'RESCUE', 2, 1);
END
DECLARE @id_rescue INT = (SELECT TOP 1 contact_id FROM dbo.EmergencyContacts WHERE agency_name = 'Lipa CDRRMO (Lipa Rescue)');
IF @id_rescue IS NOT NULL
BEGIN
    IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyNumbers WHERE contact_id = @id_rescue AND phone = '0915-463-5005')
        INSERT INTO dbo.EmergencyNumbers (contact_id, phone, label) VALUES (@id_rescue, '0915-463-5005', 'Mobile');
    IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyNumbers WHERE contact_id = @id_rescue AND phone = '(043) 756-0127')
        INSERT INTO dbo.EmergencyNumbers (contact_id, phone, label) VALUES (@id_rescue, '(043) 756-0127', 'Landline');
    IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyNumbers WHERE contact_id = @id_rescue AND phone = '(043) 757-5164')
        INSERT INTO dbo.EmergencyNumbers (contact_id, phone, label) VALUES (@id_rescue, '(043) 757-5164', 'Landline');
END

-- 6. Seed: Lipa Bureau of Fire Protection
IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyContacts WHERE agency_name = 'Lipa Bureau of Fire Protection')
BEGIN
    INSERT INTO dbo.EmergencyContacts (agency_name, category, sort_order, is_active)
    VALUES ('Lipa Bureau of Fire Protection', 'BFP', 3, 1);
END
DECLARE @id_bfp INT = (SELECT TOP 1 contact_id FROM dbo.EmergencyContacts WHERE agency_name = 'Lipa Bureau of Fire Protection');
IF @id_bfp IS NOT NULL
BEGIN
    IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyNumbers WHERE contact_id = @id_bfp AND phone = '0927-575-8065')
        INSERT INTO dbo.EmergencyNumbers (contact_id, phone, label) VALUES (@id_bfp, '0927-575-8065', 'Mobile');
    IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyNumbers WHERE contact_id = @id_bfp AND phone = '(043) 757-4618')
        INSERT INTO dbo.EmergencyNumbers (contact_id, phone, label) VALUES (@id_bfp, '(043) 757-4618', 'Landline');
END

-- 7. Seed: Lipa Philippine National Police
IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyContacts WHERE agency_name = 'Lipa Philippine National Police')
BEGIN
    INSERT INTO dbo.EmergencyContacts (agency_name, category, sort_order, is_active)
    VALUES ('Lipa Philippine National Police', 'PNP', 4, 1);
END
DECLARE @id_pnp INT = (SELECT TOP 1 contact_id FROM dbo.EmergencyContacts WHERE agency_name = 'Lipa Philippine National Police');
IF @id_pnp IS NOT NULL
BEGIN
    IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyNumbers WHERE contact_id = @id_pnp AND phone = '0977-744-9692')
        INSERT INTO dbo.EmergencyNumbers (contact_id, phone, label) VALUES (@id_pnp, '0977-744-9692', 'Mobile');
    IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyNumbers WHERE contact_id = @id_pnp AND phone = '(043) 702-3832')
        INSERT INTO dbo.EmergencyNumbers (contact_id, phone, label) VALUES (@id_pnp, '(043) 702-3832', 'Landline');
END

-- 8. Seed: Lipa Traffic Management Division
IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyContacts WHERE agency_name = 'Lipa Traffic Management Division')
BEGIN
    INSERT INTO dbo.EmergencyContacts (agency_name, category, sort_order, is_active)
    VALUES ('Lipa Traffic Management Division', 'TMD', 5, 1);
END
DECLARE @id_tmd INT = (SELECT TOP 1 contact_id FROM dbo.EmergencyContacts WHERE agency_name = 'Lipa Traffic Management Division');
IF @id_tmd IS NOT NULL
BEGIN
    IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyNumbers WHERE contact_id = @id_tmd AND phone = '(043) 702-6454')
        INSERT INTO dbo.EmergencyNumbers (contact_id, phone, label) VALUES (@id_tmd, '(043) 702-6454', 'Landline');
    IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyNumbers WHERE contact_id = @id_tmd AND phone = '(043) 404-9152')
        INSERT INTO dbo.EmergencyNumbers (contact_id, phone, label) VALUES (@id_tmd, '(043) 404-9152', 'Landline');
END

-- 9. Seed: Batangas II Electric Cooperative Inc.
IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyContacts WHERE agency_name = 'Batangas II Electric Cooperative Inc.')
BEGIN
    INSERT INTO dbo.EmergencyContacts (agency_name, category, sort_order, is_active)
    VALUES ('Batangas II Electric Cooperative Inc.', 'POWER', 6, 1);
END
DECLARE @id_power INT = (SELECT TOP 1 contact_id FROM dbo.EmergencyContacts WHERE agency_name = 'Batangas II Electric Cooperative Inc.');
IF @id_power IS NOT NULL
BEGIN
    IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyNumbers WHERE contact_id = @id_power AND phone = '0917-504-9254')
        INSERT INTO dbo.EmergencyNumbers (contact_id, phone, label) VALUES (@id_power, '0917-504-9254', 'Mobile');
    IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyNumbers WHERE contact_id = @id_power AND phone = '0998-892-0145')
        INSERT INTO dbo.EmergencyNumbers (contact_id, phone, label) VALUES (@id_power, '0998-892-0145', 'Mobile');
    IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyNumbers WHERE contact_id = @id_power AND phone = '(043) 756-6337')
        INSERT INTO dbo.EmergencyNumbers (contact_id, phone, label) VALUES (@id_power, '(043) 756-6337', 'Landline');
END

-- 10. Seed: Metro Lipa Water District
IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyContacts WHERE agency_name = 'Metro Lipa Water District')
BEGIN
    INSERT INTO dbo.EmergencyContacts (agency_name, category, sort_order, is_active)
    VALUES ('Metro Lipa Water District', 'MLWD', 7, 1);
END
DECLARE @id_mlwd INT = (SELECT TOP 1 contact_id FROM dbo.EmergencyContacts WHERE agency_name = 'Metro Lipa Water District');
IF @id_mlwd IS NOT NULL
BEGIN
    IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyNumbers WHERE contact_id = @id_mlwd AND phone = '(043) 756-1611')
        INSERT INTO dbo.EmergencyNumbers (contact_id, phone, label) VALUES (@id_mlwd, '(043) 756-1611', 'Landline');
    IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyNumbers WHERE contact_id = @id_mlwd AND phone = '(043) 756-1118')
        INSERT INTO dbo.EmergencyNumbers (contact_id, phone, label) VALUES (@id_mlwd, '(043) 756-1118', 'Landline');
END

-- 11. Seed: Red Cross Lipa
IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyContacts WHERE agency_name = 'Red Cross Lipa')
BEGIN
    INSERT INTO dbo.EmergencyContacts (agency_name, category, sort_order, is_active)
    VALUES ('Red Cross Lipa', 'MEDICAL', 8, 1);
END
DECLARE @id_med INT = (SELECT TOP 1 contact_id FROM dbo.EmergencyContacts WHERE agency_name = 'Red Cross Lipa');
IF @id_med IS NOT NULL
BEGIN
    IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyNumbers WHERE contact_id = @id_med AND phone = '0998-957-0443')
        INSERT INTO dbo.EmergencyNumbers (contact_id, phone, label) VALUES (@id_med, '0998-957-0443', 'Mobile');
    IF NOT EXISTS (SELECT 1 FROM dbo.EmergencyNumbers WHERE contact_id = @id_med AND phone = '(043) 740-0768')
        INSERT INTO dbo.EmergencyNumbers (contact_id, phone, label) VALUES (@id_med, '(043) 740-0768', 'Landline');
END
GO
