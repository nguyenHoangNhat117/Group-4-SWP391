-- Restore previous application only if the new workflow has not been used.
SET XACT_ABORT ON;
BEGIN TRANSACTION;
IF COL_LENGTH('dbo.StayCharge','ExtensionRequestType') IS NOT NULL
BEGIN
    EXEC(N'IF EXISTS(SELECT 1 FROM dbo.StayCharge WITH(TABLOCKX,HOLDLOCK) WHERE ExtensionRequestType IS NOT NULL)
        THROW 51002,N''Đã có yêu cầu tài chính. Giữ dữ liệu để đối soát.'',1;');
    ALTER TABLE dbo.StayCharge DROP CONSTRAINT CK_StayCharge_ExtensionRequest;
    ALTER TABLE dbo.StayCharge DROP COLUMN ExtensionRequestType,ExtensionRequestAmount;
END;
COMMIT;
