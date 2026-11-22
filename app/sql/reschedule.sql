-- Schema Migration: Add Reschedule and Decision Tracking to meeting_requests
-- Guarded with IF COL_LENGTH for Microsoft SQL Server

IF COL_LENGTH('dbo.meeting_requests', 'proposed_date') IS NULL
BEGIN
    ALTER TABLE dbo.meeting_requests ADD proposed_date NVARCHAR(20) NULL;
END
GO

IF COL_LENGTH('dbo.meeting_requests', 'proposed_time') IS NULL
BEGIN
    ALTER TABLE dbo.meeting_requests ADD proposed_time NVARCHAR(20) NULL;
END
GO

IF COL_LENGTH('dbo.meeting_requests', 'reschedule_count') IS NULL
BEGIN
    ALTER TABLE dbo.meeting_requests ADD reschedule_count INT NOT NULL DEFAULT 0;
END
GO

IF COL_LENGTH('dbo.meeting_requests', 'decided_by') IS NULL
BEGIN
    ALTER TABLE dbo.meeting_requests ADD decided_by NVARCHAR(120) NULL;
END
GO

IF COL_LENGTH('dbo.meeting_requests', 'decided_at') IS NULL
BEGIN
    ALTER TABLE dbo.meeting_requests ADD decided_at DATETIME NULL;
END
GO
