-- Run on the application database after backing it up. Requires the room supply catalog.
SET XACT_ABORT ON;
SET LOCK_TIMEOUT 10000;

IF OBJECT_ID(N'dbo.StayDamageRate', N'U') IS NULL
   AND COL_LENGTH(N'dbo.RoomSupply', N'LegacyRateID') IS NULL
   AND COL_LENGTH(N'dbo.StayCharge', N'DamageRateID') IS NULL
    RETURN;

IF OBJECT_ID(N'dbo.StayDamageRate', N'U') IS NULL
   OR COL_LENGTH(N'dbo.RoomSupply', N'LegacyRateID') IS NULL
   OR COL_LENGTH(N'dbo.StayCharge', N'DamageRateID') IS NULL
    THROW 51000, 'Unexpected legacy schema. Check the supply catalog and charge history.', 1;

BEGIN TRY
    BEGIN TRANSACTION;
    -- Compile legacy column references only when those columns still exist.
    EXEC sys.sp_executesql N'
        IF EXISTS (
            SELECT 1 FROM dbo.StayDamageRate r WITH (TABLOCKX, HOLDLOCK)
            WHERE NOT EXISTS (
                SELECT 1 FROM dbo.RoomSupply s WITH (TABLOCKX, HOLDLOCK)
                WHERE s.LegacyRateID = r.RateID AND s.ItemName = r.ItemName
                  AND s.UnitPrice = r.UnitPrice
            )
        ) THROW 51001, ''Check unmapped or changed supply prices before removal.'', 1;

        IF EXISTS (
            SELECT 1 FROM dbo.StayCharge WITH (TABLOCKX, HOLDLOCK)
            WHERE DamageRateID IS NOT NULL
              AND (NULLIF(LTRIM(RTRIM(Title)), N'''') IS NULL OR UnitPrice IS NULL OR Amount IS NULL)
        ) THROW 51002, ''Incomplete historical charge details.'', 1;';

    -- SQL Server generates the RoomSupply constraint name on each installation.
    DECLARE @drop nvarchar(max) = N'';
    SELECT @drop += N'ALTER TABLE dbo.' + QUOTENAME(OBJECT_NAME(f.parent_object_id))
                  + N' DROP CONSTRAINT ' + QUOTENAME(f.name) + N';'
    FROM sys.foreign_keys f
    JOIN sys.foreign_key_columns c ON c.constraint_object_id = f.object_id
    WHERE f.referenced_object_id = OBJECT_ID(N'dbo.StayDamageRate')
      AND ((f.parent_object_id = OBJECT_ID(N'dbo.RoomSupply')
            AND COL_NAME(c.parent_object_id,c.parent_column_id) = N'LegacyRateID')
        OR (f.parent_object_id = OBJECT_ID(N'dbo.StayCharge')
            AND COL_NAME(c.parent_object_id,c.parent_column_id) = N'DamageRateID'));
    EXEC sys.sp_executesql @drop;
    ALTER TABLE dbo.RoomSupply DROP COLUMN LegacyRateID;
    ALTER TABLE dbo.StayCharge DROP COLUMN DamageRateID;
    DROP TABLE dbo.StayDamageRate;
    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF XACT_STATE() <> 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
