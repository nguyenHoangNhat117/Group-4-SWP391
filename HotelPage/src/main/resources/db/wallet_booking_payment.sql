-- Run against the hotel database before deploying wallet booking payments.
USE [HotelDB];
GO
SET XACT_ABORT ON;
BEGIN TRANSACTION;
IF COL_LENGTH('dbo.Payment', 'WalletExpiresAt') IS NULL
    ALTER TABLE dbo.Payment ADD WalletExpiresAt DATETIME2 NULL;
IF COL_LENGTH('dbo.WalletTopUp', 'PaymentID') IS NULL
    ALTER TABLE dbo.WalletTopUp ADD PaymentID INT NULL
        CONSTRAINT FK_WalletTopUp_Payment REFERENCES dbo.Payment(PaymentID);
COMMIT TRANSACTION;
GO
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name='UX_WalletTopUp_PendingPayment' AND object_id=OBJECT_ID('dbo.WalletTopUp'))
    CREATE UNIQUE INDEX UX_WalletTopUp_PendingPayment ON dbo.WalletTopUp(PaymentID)
        WHERE PaymentID IS NOT NULL AND Status='pending';
