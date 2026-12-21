-- Run after room_departure.sql. This migration preserves existing departure history.
SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF OBJECT_ID('dbo.RoomDepartureLog','U') IS NULL
    THROW 50001, 'Run room_departure.sql first.', 1;

IF COL_LENGTH('dbo.RoomDepartureLog','ContactState') IS NULL
    ALTER TABLE dbo.RoomDepartureLog ADD ContactState varchar(20) NULL
        CONSTRAINT CK_RoomDeparture_Contact CHECK (ContactState IN ('not_contacted','contacted','unreachable'));
IF COL_LENGTH('dbo.RoomDepartureLog','RoomState') IS NULL
    ALTER TABLE dbo.RoomDepartureLog ADD RoomState varchar(20) NULL
        CONSTRAINT CK_RoomDeparture_Room CHECK (RoomState IN ('unchecked','occupied','belongings','vacant'));
IF COL_LENGTH('dbo.RoomDepartureLog','CheckedLocal') IS NULL
    ALTER TABLE dbo.RoomDepartureLog ADD CheckedLocal datetime2(0) NULL;
IF COL_LENGTH('dbo.RoomDepartureLog','NextCheckLocal') IS NULL
    ALTER TABLE dbo.RoomDepartureLog ADD NextCheckLocal datetime2(0) NULL;
IF COL_LENGTH('dbo.RoomDepartureLog','AssignedTo') IS NULL
    ALTER TABLE dbo.RoomDepartureLog ADD AssignedTo int NULL REFERENCES dbo.[User](UserID);

COMMIT;
