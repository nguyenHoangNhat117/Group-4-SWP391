IF COL_LENGTH('dbo.Customer', 'City') IS NULL
    ALTER TABLE dbo.Customer ADD City nvarchar(50) NULL;
