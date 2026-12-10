-- Run in the existing HotelPage database during deployment.
-- Preserve account IDs referenced by audit and transaction records.
USE [HotelDB];
GO
SET XACT_ABORT ON;

BEGIN TRY
    BEGIN TRANSACTION;

    UPDATE dbo.[User]
    SET [Role] = N'staff', AccountStatus = N'inactive'
    WHERE [Role] = N'manager';

    IF EXISTS (
        SELECT 1
        FROM sys.check_constraints
        WHERE parent_object_id = OBJECT_ID(N'dbo.[User]')
          AND name = N'CK_User_Role'
    )
        ALTER TABLE dbo.[User] DROP CONSTRAINT CK_User_Role;

    ALTER TABLE dbo.[User] WITH CHECK ADD CONSTRAINT CK_User_Role
        CHECK ([Role] IN (N'customer', N'staff', N'admin', N'it_support'));

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF XACT_STATE() <> 0
        ROLLBACK TRANSACTION;
    THROW;
END CATCH;
