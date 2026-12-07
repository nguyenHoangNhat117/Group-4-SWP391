-- UC-28. Run after equipment_rental.sql and counter_qr.sql.
SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF OBJECT_ID(N'dbo.StayCharge', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.StayCharge (
        ChargeID int IDENTITY PRIMARY KEY,
        BookingID int NOT NULL REFERENCES dbo.Booking(BookingID),
        BookingDetailID int NULL REFERENCES dbo.BookingDetail(BookingDetailID),
        EquipmentID int NULL REFERENCES dbo.Equipment(EquipmentID),
        OriginalChargeID int NULL REFERENCES dbo.StayCharge(ChargeID),
        Kind varchar(12) NOT NULL,
        Status varchar(10) NOT NULL,
        Title nvarchar(250) NOT NULL,
        Note nvarchar(500) NULL,
        Quantity int NOT NULL,
        UnitPrice decimal(18, 2) NOT NULL,
        Amount decimal(18, 2) NOT NULL,
        RentalStart date NULL,
        RentalEnd date NULL,
        StockReleased bit NOT NULL DEFAULT 0,
        PostedAfterCheckout bit NOT NULL DEFAULT 0,
        RefundCredit decimal(18, 2) NOT NULL DEFAULT 0,
        CreditUsed decimal(18, 2) NOT NULL DEFAULT 0,
        CreatedBy int NOT NULL REFERENCES dbo.[User](UserID),
        CreatedAt datetime2(7) NOT NULL DEFAULT SYSUTCDATETIME(),
        ReviewedBy int NULL REFERENCES dbo.[User](UserID),
        ReviewedAt datetime2(7) NULL,
        ReviewNote nvarchar(500) NULL,
        RequestKey uniqueidentifier NOT NULL UNIQUE,
        CONSTRAINT CK_StayCharge_Kind CHECK (Kind IN ('service','rental','damage','adjustment')),
        CONSTRAINT CK_StayCharge_Status CHECK (Status IN ('pending','posted','rejected') AND (Kind='damage' OR Status='posted')),
        CONSTRAINT CK_StayCharge_Amount CHECK (
            Quantity>0 AND UnitPrice>=0 AND RefundCredit>=0 AND CreditUsed>=0
            AND ((Kind='adjustment' AND OriginalChargeID IS NOT NULL AND Amount<0)
                OR (Kind<>'adjustment' AND OriginalChargeID IS NULL AND Amount>=0))
        ),
        CONSTRAINT CK_StayCharge_Rental CHECK (
            (Kind='rental' AND EquipmentID IS NOT NULL AND BookingDetailID IS NOT NULL
                AND RentalStart IS NOT NULL AND RentalEnd IS NOT NULL AND RentalEnd>RentalStart)
            OR (Kind<>'rental' AND RentalStart IS NULL AND RentalEnd IS NULL AND StockReleased=0)
        )
    );
    CREATE INDEX IX_StayCharge_Booking ON dbo.StayCharge(BookingID, Status, ChargeID);
    CREATE INDEX IX_StayCharge_Rental ON dbo.StayCharge(EquipmentID, RentalStart, RentalEnd)
        INCLUDE (BookingID, Quantity) WHERE Kind='rental' AND StockReleased=0;
    CREATE INDEX IX_StayCharge_Review ON dbo.StayCharge(Status, Kind, CreatedAt);
END;

IF OBJECT_ID(N'dbo.StayChargeRefund', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.StayChargeRefund (
        RefundID int IDENTITY PRIMARY KEY,
        BookingID int NOT NULL REFERENCES dbo.Booking(BookingID),
        Amount decimal(18, 2) NOT NULL CHECK (Amount>0),
        Method varchar(20) NOT NULL,
        Reference nvarchar(100) NULL,
        CreatedBy int NOT NULL REFERENCES dbo.[User](UserID),
        CreatedAt datetime2(7) NOT NULL DEFAULT SYSUTCDATETIME(),
        RequestKey uniqueidentifier NOT NULL UNIQUE,
        CONSTRAINT CK_StayChargeRefund_Method CHECK (Method IN ('cash','bank_transfer','e_wallet'))
    );
    CREATE INDEX IX_StayChargeRefund_Booking ON dbo.StayChargeRefund(BookingID);
    CREATE UNIQUE INDEX UX_StayChargeRefund_Reference ON dbo.StayChargeRefund(Reference) WHERE Reference IS NOT NULL;
END;

-- Upgrade databases that already ran UC-28 with only cash and bank refunds.
IF OBJECT_ID(N'dbo.CK_StayChargeRefund_Method', N'C') IS NULL
BEGIN
    DECLARE @oldRefundMethod sysname;
    SELECT @oldRefundMethod = name
    FROM sys.check_constraints
    WHERE parent_object_id = OBJECT_ID(N'dbo.StayChargeRefund', N'U')
      AND parent_column_id = COLUMNPROPERTY(parent_object_id, N'Method', 'ColumnId')
      AND definition LIKE '%bank_transfer%';
    IF @oldRefundMethod IS NOT NULL
    BEGIN
        DECLARE @dropRefundMethod nvarchar(300) =
            N'ALTER TABLE dbo.StayChargeRefund DROP CONSTRAINT ' + QUOTENAME(@oldRefundMethod);
        EXEC sys.sp_executesql @dropRefundMethod;
    END;
    ALTER TABLE dbo.StayChargeRefund ADD CONSTRAINT CK_StayChargeRefund_Method
        CHECK (Method IN ('cash','bank_transfer','e_wallet'));
END;

-- Copy earlier manual charges into the itemized ledger. Their amounts are already in Booking.TotalPrice.
INSERT dbo.StayCharge(BookingID,Kind,Status,Title,Note,Quantity,UnitPrice,Amount,CreatedBy,CreatedAt,RequestKey)
SELECT c.BookingID,'service','posted',LEFT(c.Description,250),
       CASE WHEN LEN(c.Description)>250 THEN c.Description END,1,c.Amount,c.Amount,c.CreatedByUserID,c.CreatedAt,c.RequestKey
FROM dbo.OfflineCharge c
JOIN dbo.OfflineBookingEvent e ON e.RequestKey=c.RequestKey AND e.BookingID=c.BookingID AND e.Action='charge'
WHERE NOT EXISTS (SELECT 1 FROM dbo.StayCharge s WHERE s.RequestKey=c.RequestKey);

COMMIT TRANSACTION;
GO
