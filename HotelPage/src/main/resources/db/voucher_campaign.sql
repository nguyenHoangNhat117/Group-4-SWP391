USE [HotelDB];
GO
SET XACT_ABORT ON;
SET ANSI_NULLS ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET QUOTED_IDENTIFIER ON;
SET NUMERIC_ROUNDABORT OFF;

IF OBJECT_ID(N'dbo.Payment', N'U') IS NULL OR OBJECT_ID(N'dbo.Discount', N'U') IS NULL
    OR OBJECT_ID(N'dbo.RoomType', N'U') IS NULL
    THROW 50040, 'Run the voucher migration in the HotelDB database after importing the base schema.', 1;

BEGIN TRANSACTION;

IF COL_LENGTH(N'dbo.Discount', N'IsArchived') IS NULL
BEGIN
    ALTER TABLE dbo.Discount ADD IsArchived BIT NOT NULL
        CONSTRAINT DF_Discount_IsArchived DEFAULT (0);
    EXEC(N'ALTER TABLE dbo.Discount ADD CONSTRAINT CK_Discount_ArchivedInactive
        CHECK (IsArchived = 0 OR (IsActive IS NOT NULL AND IsActive = 0))');
END;

IF COL_LENGTH(N'dbo.Discount', N'Campaign') IS NULL
BEGIN
    ALTER TABLE dbo.Discount ADD Campaign VARCHAR(20) NOT NULL
        CONSTRAINT DF_Discount_Campaign DEFAULT ('GENERAL')
        CONSTRAINT CK_Discount_Campaign CHECK (Campaign IN (
            'GENERAL', 'SPRING', 'SUMMER', 'AUTUMN', 'WINTER', 'IMPORTANT_DATE', 'HOLIDAY'
        ));
END;

-- Create the replacement first so existing active duplicates fail before dropping any constraint.
IF NOT EXISTS (SELECT 1 FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'dbo.Discount') AND name = N'UX_Discount_ActiveCode')
    CREATE UNIQUE INDEX UX_Discount_ActiveCode ON dbo.Discount(Code) WHERE IsActive = 1;

-- The base schema has two system-named unique constraints on Code.
-- Also support an installation that used a standalone unfiltered unique index.
DECLARE @dropGlobalCodeUniqueness NVARCHAR(MAX) = N'';
SELECT @dropGlobalCodeUniqueness = @dropGlobalCodeUniqueness
    + CASE WHEN i.is_unique_constraint = 1
        THEN N'ALTER TABLE dbo.Discount DROP CONSTRAINT ' + QUOTENAME(i.name)
        ELSE N'DROP INDEX ' + QUOTENAME(i.name) + N' ON dbo.Discount' END + N';'
FROM sys.indexes AS i
JOIN sys.index_columns AS ic ON ic.object_id = i.object_id AND ic.index_id = i.index_id
    AND ic.key_ordinal = 1
JOIN sys.columns AS c ON c.object_id = ic.object_id AND c.column_id = ic.column_id
WHERE i.object_id = OBJECT_ID(N'dbo.Discount') AND i.is_unique = 1
    AND i.is_primary_key = 0 AND i.has_filter = 0 AND c.name = N'Code'
    AND NOT EXISTS (SELECT 1 FROM sys.index_columns AS other
        WHERE other.object_id = i.object_id AND other.index_id = i.index_id AND other.key_ordinal > 1);
EXEC sys.sp_executesql @dropGlobalCodeUniqueness;

IF COL_LENGTH(N'dbo.Discount', N'ProgramName') IS NULL
BEGIN
    ALTER TABLE dbo.Discount ADD ProgramName NVARCHAR(100) NULL,
        PerCustomerLimit INT NULL;
    EXEC(N'ALTER TABLE dbo.Discount ADD CONSTRAINT CK_Discount_UsageConditions CHECK (
        (ProgramName IS NULL AND PerCustomerLimit IS NULL)
        OR (ProgramName IS NOT NULL AND LEN(ProgramName) BETWEEN 5 AND 100
            AND PerCustomerLimit IS NOT NULL AND PerCustomerLimit BETWEEN 1 AND 10
            AND SaleOff BETWEEN 1 AND 100 AND SaleOff = FLOOR(SaleOff)
            AND (MinimumAmount IS NULL OR (MinimumAmount >= 0 AND MinimumAmount % 1000 = 0))
            AND (MaximumDiscount IS NULL OR (MaximumDiscount >= 10000 AND MaximumDiscount = FLOOR(MaximumDiscount)))
            AND (SaleOff <= 20 OR MaximumDiscount IS NOT NULL)
            AND StartDate IS NOT NULL AND EndDate IS NOT NULL AND StartDate <= EndDate)
    )');
END;

-- Older installations may not have the payment columns from the base schema.
IF COL_LENGTH(N'dbo.Payment', N'DiscountID') IS NULL
BEGIN
    ALTER TABLE dbo.Payment ADD DiscountID INT NULL
        CONSTRAINT FK_Payment_Discount REFERENCES dbo.Discount(DiscountID);
END;

IF COL_LENGTH(N'dbo.Payment', N'DiscountAmount') IS NULL
BEGIN
    ALTER TABLE dbo.Payment ADD DiscountAmount DECIMAL(18,2) NULL;
END;

IF NOT EXISTS (SELECT 1 FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'dbo.Payment') AND name = N'IX_Payment_DiscountUsage')
BEGIN
    EXEC(N'CREATE INDEX IX_Payment_DiscountUsage ON dbo.Payment(DiscountID, PaymentStatus, BookingID)
        WHERE DiscountID IS NOT NULL');
END;

IF OBJECT_ID(N'dbo.DiscountRoomType', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.DiscountRoomType (
        DiscountID INT NOT NULL REFERENCES dbo.Discount(DiscountID),
        RoomTypeID INT NOT NULL REFERENCES dbo.RoomType(RoomTypeID),
        CONSTRAINT PK_DiscountRoomType PRIMARY KEY (DiscountID, RoomTypeID)
    );
END;

COMMIT TRANSACTION;
