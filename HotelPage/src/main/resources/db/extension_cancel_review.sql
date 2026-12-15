-- Run after stay_extension_folio.sql, before deploying the new application.
SET XACT_ABORT ON;
BEGIN TRANSACTION;
IF COL_LENGTH('dbo.StayCharge','ExtensionFrom') IS NULL
    THROW 51000,N'Cần chạy stay_extension_folio.sql trước.',1;
IF COL_LENGTH('dbo.StayCharge','CancelState') IS NULL
BEGIN
    ALTER TABLE dbo.StayCharge ADD
        CancelRequestKey uniqueidentifier NULL,
        CancelRequestedBy int NULL CONSTRAINT FK_StayCharge_CancelStaff REFERENCES dbo.[User](UserID),
        CancelRequestedAt datetime2(7) NULL,
        CancelReason nvarchar(500) NULL,
        CancelState varchar(10) NULL;
    EXEC(N'ALTER TABLE dbo.StayCharge ADD CONSTRAINT CK_StayCharge_CancelState CHECK (
        CancelState IS NULL OR (Kind=''extension'' AND CancelState IN (''pending'',''approved'',''rejected'')
        AND CancelRequestKey IS NOT NULL AND CancelRequestedBy IS NOT NULL
        AND CancelRequestedAt IS NOT NULL AND CancelReason IS NOT NULL))');
END;
COMMIT;
