-- Apply to HotelDB before deploying the stay extension workflow.
SET XACT_ABORT ON;
BEGIN TRANSACTION;
IF COL_LENGTH('dbo.Booking', 'StayExtensionKey') IS NULL
    ALTER TABLE dbo.Booking ADD
        StayExtensionKey varchar(36) NULL,
        StayExtensionFrom date NULL,
        StayExtensionTo date NULL,
        StayExtensionAmount decimal(18,2) NULL,
        StayExtensionExpiresAt datetime2(7) NULL;
COMMIT TRANSACTION;
GO
