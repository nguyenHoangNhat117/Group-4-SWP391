-- Run after late_checkout.sql.
SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF OBJECT_ID(N'dbo.BookingDepartureFollowUp', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.BookingDepartureFollowUp (
        BookingID int NOT NULL,
        CheckoutDate date NOT NULL,
        Finding varchar(16) NOT NULL,
        Note nvarchar(500) NOT NULL,
        ObservedAt datetime2(7) NOT NULL,
        ObservedBy int NOT NULL,
        CheckedAt datetime2(7) NULL, -- UTC, distinct from the actual handover
        RequestKey varchar(36) NOT NULL,
        ReviewedAt datetime2(7) NULL,
        ReviewedBy int NULL,
        ReviewNote nvarchar(500) NULL,
        CONSTRAINT PK_BookingDepartureFollowUp PRIMARY KEY (BookingID, CheckoutDate),
        CONSTRAINT FK_BookingDepartureFollowUp_Booking FOREIGN KEY (BookingID) REFERENCES dbo.Booking(BookingID),
        CONSTRAINT FK_BookingDepartureFollowUp_ObservedBy FOREIGN KEY (ObservedBy) REFERENCES dbo.[User](UserID),
        CONSTRAINT FK_BookingDepartureFollowUp_ReviewedBy FOREIGN KEY (ReviewedBy) REFERENCES dbo.[User](UserID),
        CONSTRAINT CK_BookingDepartureFollowUp_Finding CHECK (Finding IN ('unreachable','still_in','vacant_unknown','vacant_verified')),
        CONSTRAINT CK_BookingDepartureFollowUp_Checked CHECK (Finding<>'vacant_unknown' OR CheckedAt IS NOT NULL),
        CONSTRAINT CK_BookingDepartureFollowUp_Review CHECK (
            (ReviewedAt IS NULL AND ReviewedBy IS NULL AND ReviewNote IS NULL)
            OR (Finding='vacant_unknown' AND ReviewedAt IS NOT NULL AND ReviewedBy IS NOT NULL AND ReviewNote IS NOT NULL)
        )
    );
END;

COMMIT TRANSACTION;
GO
