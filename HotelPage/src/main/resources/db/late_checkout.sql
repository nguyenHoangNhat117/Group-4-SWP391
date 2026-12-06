-- UC-27. Run on HotelDB before deploying late checkout.
SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF OBJECT_ID(N'dbo.BookingLateCheckout', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.BookingLateCheckout (
        BookingID int NOT NULL,
        CheckoutDate date NOT NULL,
        ApprovedTime time(0) NULL,
        HandedOverAt datetime2(7) NULL, -- UTC
        Fee decimal(18, 2) NULL,
        CONSTRAINT PK_BookingLateCheckout PRIMARY KEY (BookingID, CheckoutDate),
        CONSTRAINT FK_BookingLateCheckout_Booking FOREIGN KEY (BookingID) REFERENCES dbo.Booking(BookingID),
        CONSTRAINT CK_BookingLateCheckout_Fee CHECK (
            (HandedOverAt IS NULL AND Fee IS NULL)
            OR (HandedOverAt IS NOT NULL AND Fee IS NOT NULL AND Fee >= 0)
        )
    );
END;

COMMIT TRANSACTION;
GO
