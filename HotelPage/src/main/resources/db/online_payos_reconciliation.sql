IF COL_LENGTH('dbo.Payment', 'PayOSNextCheckAt') IS NULL
    ALTER TABLE dbo.Payment ADD PayOSNextCheckAt DATETIME2 NULL;
GO
IF COL_LENGTH('dbo.Payment', 'PayOSCreateLeaseUntil') IS NULL
    ALTER TABLE dbo.Payment ADD PayOSCreateLeaseUntil DATETIME2 NULL;
GO
IF COL_LENGTH('dbo.Payment', 'PayOSReceivedAmount') IS NULL
    ALTER TABLE dbo.Payment ADD PayOSReceivedAmount DECIMAL(18,0) NULL;
GO
IF COL_LENGTH('dbo.Payment', 'PayOSExpectedAmount') IS NULL
    ALTER TABLE dbo.Payment ADD PayOSExpectedAmount DECIMAL(18,2) NULL;
GO
