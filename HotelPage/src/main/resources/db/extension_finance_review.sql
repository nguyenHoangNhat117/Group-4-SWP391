-- Stop the previous application before migrating. Run after stay_extension_folio.sql.
SET XACT_ABORT ON;
BEGIN TRANSACTION;
IF COL_LENGTH('dbo.StayCharge','ExtensionFrom') IS NULL
    THROW 51000,N'Cần cài stay_extension_folio.sql trước.',1;

-- Also support databases that skipped the previous cancellation workflow.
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
IF COL_LENGTH('dbo.StayCharge','ExtensionRequestType') IS NULL
BEGIN
    EXEC(N'IF EXISTS(SELECT 1 FROM dbo.StayCharge WITH(TABLOCKX,HOLDLOCK) WHERE CancelState=''pending'')
    BEGIN
        SELECT BookingID,ChargeID,Title,CancelReason FROM dbo.StayCharge WHERE CancelState=''pending'';
        THROW 51001,N''Còn yêu cầu hủy cũ. Xử lý trên bản cũ trước khi nâng cấp.'',1;
    END');
    ALTER TABLE dbo.StayCharge ADD ExtensionRequestType varchar(12) NULL, ExtensionRequestAmount decimal(18,2) NULL;
    EXEC(N'ALTER TABLE dbo.StayCharge ADD CONSTRAINT CK_StayCharge_ExtensionRequest CHECK (
        (ExtensionRequestType IS NULL AND ExtensionRequestAmount IS NULL AND (CancelState IS NULL OR CancelState<>''pending''))
        OR (Kind=''extension'' AND CancelState IS NOT NULL AND ExtensionRequestType IS NOT NULL
          AND ExtensionRequestType IN (''refund'',''reduction'') AND ExtensionRequestAmount IS NOT NULL
          AND ExtensionRequestAmount>0 AND ExtensionRequestAmount<=Amount))');
END;
COMMIT;
