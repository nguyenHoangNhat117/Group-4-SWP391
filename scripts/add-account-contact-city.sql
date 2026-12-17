IF COL_LENGTH('dbo.AccountContact', 'City') IS NULL
    ALTER TABLE dbo.AccountContact ADD City nvarchar(50) NULL;
