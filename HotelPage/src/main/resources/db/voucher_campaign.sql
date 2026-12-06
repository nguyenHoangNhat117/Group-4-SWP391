SET XACT_ABORT ON;

IF COL_LENGTH(N'dbo.Discount', N'Campaign') IS NULL
BEGIN
    ALTER TABLE dbo.Discount ADD Campaign VARCHAR(20) NOT NULL
        CONSTRAINT DF_Discount_Campaign DEFAULT ('GENERAL')
        CONSTRAINT CK_Discount_Campaign CHECK (Campaign IN (
            'GENERAL', 'SPRING', 'SUMMER', 'AUTUMN', 'WINTER', 'IMPORTANT_DATE', 'HOLIDAY'
        ));
END;
