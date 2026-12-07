SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF COL_LENGTH(N'dbo.BookingDetail',N'ActualAdults') IS NULL
    ALTER TABLE dbo.BookingDetail ADD ActualAdults int NULL;
IF COL_LENGTH(N'dbo.BookingDetail',N'ActualChildren') IS NULL
    ALTER TABLE dbo.BookingDetail ADD ActualChildren int NULL;
IF COL_LENGTH(N'dbo.BookingDetail',N'ActualInfants') IS NULL
    ALTER TABLE dbo.BookingDetail ADD ActualInfants int NULL;

IF OBJECT_ID(N'dbo.CK_BookingDetail_ActualParty',N'C') IS NULL
    EXEC(N'ALTER TABLE dbo.BookingDetail ADD CONSTRAINT CK_BookingDetail_ActualParty CHECK (
        (ActualAdults IS NULL AND ActualChildren IS NULL AND ActualInfants IS NULL)
        OR (ActualAdults IS NOT NULL AND ActualChildren IS NOT NULL AND ActualInfants IS NOT NULL
            AND ActualAdults BETWEEN 0 AND 1000 AND ActualChildren BETWEEN 0 AND 1000
            AND ActualInfants BETWEEN 0 AND 1000 AND (ActualAdults > 0 OR (ActualChildren = 0 AND ActualInfants = 0))
            AND ActualAdults + ActualChildren + ActualInfants = COALESCE(ActualGuestCount,0))
    );');

COMMIT TRANSACTION;
