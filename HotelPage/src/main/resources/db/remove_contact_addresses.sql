-- Run on the application database after a verified backup.
-- Permanently removes historical addresses and booking countries, including non-NULL values.
SET XACT_ABORT ON;
IF COL_LENGTH(N'dbo.AccountContact', N'ContactVersion') IS NULL
    OR COL_LENGTH(N'dbo.Customer', N'CustomerID') IS NULL
    OR COL_LENGTH(N'dbo.Booking', N'ContactEmail') IS NULL
    THROW 51280, 'Select the 17.12 hotel application database.', 1;

BEGIN TRY
    BEGIN TRANSACTION;
    ALTER TABLE dbo.AccountContact DROP COLUMN IF EXISTS Country;
    ALTER TABLE dbo.AccountContact DROP COLUMN IF EXISTS City;
    ALTER TABLE dbo.AccountContact DROP COLUMN IF EXISTS Street;
    ALTER TABLE dbo.Customer DROP COLUMN IF EXISTS Country;
    ALTER TABLE dbo.Customer DROP COLUMN IF EXISTS City;
    ALTER TABLE dbo.Customer DROP COLUMN IF EXISTS Street;
    ALTER TABLE dbo.Booking DROP COLUMN IF EXISTS ContactCountry;
    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF XACT_STATE() <> 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
