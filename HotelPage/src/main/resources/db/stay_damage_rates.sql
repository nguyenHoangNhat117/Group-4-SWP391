-- Run after stay_charges.sql in the hotel database.
SET XACT_ABORT ON;
IF OBJECT_ID(N'dbo.StayCharge', N'U') IS NULL
    THROW 50000, 'Run stay_charges.sql first.', 1;

BEGIN TRANSACTION;
IF OBJECT_ID(N'dbo.StayDamageRate', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.StayDamageRate (
        RateID int IDENTITY PRIMARY KEY,
        ItemName nvarchar(250) NOT NULL UNIQUE,
        UnitPrice decimal(18, 2) NOT NULL CHECK (
            UnitPrice > 0 AND UnitPrice <= 1000000000 AND UnitPrice = FLOOR(UnitPrice)
        ),
        Active bit NOT NULL DEFAULT 1
    );
END;
IF COL_LENGTH(N'dbo.StayCharge', N'DamageRateID') IS NULL
    ALTER TABLE dbo.StayCharge ADD DamageRateID int NULL
        CONSTRAINT FK_StayCharge_StayDamageRate REFERENCES dbo.StayDamageRate(RateID);
COMMIT TRANSACTION;
