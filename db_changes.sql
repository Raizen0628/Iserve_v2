-- Phase 1, 2, 3 & 4 Database Changes: Emergency, Borrow, Profile, Document, Complaints, Ronda, and User Directory details
-- Re-runnable T-SQL script with case-insensitive table checks for Microsoft SQL Server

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
GO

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

IF NOT EXISTS (SELECT * FROM sys.tables WHERE name = 'borrow_inventory' AND schema_id = SCHEMA_ID('dbo'))
BEGIN
    CREATE TABLE dbo.borrow_inventory (
        item_name NVARCHAR(50) PRIMARY KEY,
        total_quantity INT NOT NULL DEFAULT 0,
        available_quantity INT NOT NULL DEFAULT 0
    );
    INSERT INTO dbo.borrow_inventory (item_name, total_quantity, available_quantity) VALUES ('Table', 20, 20);
    INSERT INTO dbo.borrow_inventory (item_name, total_quantity, available_quantity) VALUES ('Chair', 150, 150);
END
GO

IF NOT EXISTS (SELECT * FROM sys.tables WHERE name = 'borrow_requests' AND schema_id = SCHEMA_ID('dbo'))
BEGIN
    CREATE TABLE dbo.borrow_requests (
        id INT IDENTITY(1,1) PRIMARY KEY,
        resident_email NVARCHAR(120) NOT NULL,
        resident_name NVARCHAR(120) NOT NULL,
        tables_requested INT NOT NULL DEFAULT 0,
        chairs_requested INT NOT NULL DEFAULT 0,
        borrow_date NVARCHAR(50) NOT NULL,
        purpose NVARCHAR(500) NOT NULL,
        status NVARCHAR(30) NOT NULL DEFAULT 'Pending',
        request_date NVARCHAR(50) NOT NULL,
        remarks NVARCHAR(500) NULL
    );
END
GO

IF COL_LENGTH('dbo.users', 'profile_picture') IS NULL
BEGIN
    ALTER TABLE dbo.users ADD profile_picture VARBINARY(MAX) NULL;
END
GO

IF COL_LENGTH('dbo.users', 'birthdate') IS NULL
BEGIN
    ALTER TABLE dbo.users ADD birthdate NVARCHAR(30) NULL;
END
GO

IF COL_LENGTH('dbo.users', 'civil_status') IS NULL
BEGIN
    ALTER TABLE dbo.users ADD civil_status NVARCHAR(30) NULL;
END
GO

IF COL_LENGTH('dbo.document_requests', 'civil_status') IS NULL
BEGIN
    ALTER TABLE dbo.document_requests ADD civil_status NVARCHAR(30) NULL;
END
GO

IF COL_LENGTH('dbo.Complaints', 'landmark') IS NULL
BEGIN
    ALTER TABLE dbo.Complaints ADD landmark NVARCHAR(200) NULL;
END
GO

IF COL_LENGTH('dbo.Complaints', 'photo_proof') IS NULL
BEGIN
    ALTER TABLE dbo.Complaints ADD photo_proof VARBINARY(MAX) NULL;
END
GO

IF COL_LENGTH('dbo.Complaints', 'latitude') IS NULL
BEGIN
    ALTER TABLE dbo.Complaints ADD latitude FLOAT NULL;
END
GO

IF COL_LENGTH('dbo.Complaints', 'longitude') IS NULL
BEGIN
    ALTER TABLE dbo.Complaints ADD longitude FLOAT NULL;
END
GO

-- RondaRequests table check and column additions
IF NOT EXISTS (SELECT * FROM sys.tables WHERE name IN ('ronda_requests', 'RondaRequests') AND schema_id = SCHEMA_ID('dbo'))
BEGIN
    CREATE TABLE dbo.RondaRequests (
        ronda_id INT IDENTITY(1,1) PRIMARY KEY,
        resident_id INT NOT NULL,
        request_date NVARCHAR(30) NOT NULL,
        request_time NVARCHAR(30) NOT NULL,
        location NVARCHAR(200) NOT NULL,
        reason NVARCHAR(150) NULL,
        notes NVARCHAR(500) NULL,
        status NVARCHAR(30) NOT NULL DEFAULT 'Pending',
        official_remarks NVARCHAR(500) NULL,
        new_date NVARCHAR(30) NULL,
        new_time NVARCHAR(30) NULL,
        handled_by INT NULL,
        assigned_tanod_id INT NULL,
        latitude FLOAT NULL,
        longitude FLOAT NULL,
        created_at DATETIME DEFAULT GETDATE(),
        updated_at DATETIME DEFAULT GETDATE()
    );
END
GO

DECLARE @rondaTable NVARCHAR(128) = (
    SELECT TOP 1 name FROM sys.tables
    WHERE name IN ('ronda_requests', 'RondaRequests') AND schema_id = SCHEMA_ID('dbo')
);

IF @rondaTable IS NOT NULL
BEGIN
    IF COL_LENGTH('dbo.' + @rondaTable, 'reason') IS NULL
        EXEC('ALTER TABLE dbo.' + @rondaTable + ' ADD reason NVARCHAR(150) NULL;');
    IF COL_LENGTH('dbo.' + @rondaTable, 'latitude') IS NULL
        EXEC('ALTER TABLE dbo.' + @rondaTable + ' ADD latitude FLOAT NULL;');
    IF COL_LENGTH('dbo.' + @rondaTable, 'longitude') IS NULL
        EXEC('ALTER TABLE dbo.' + @rondaTable + ' ADD longitude FLOAT NULL;');
END
GO
