-- UC-20: additive notification schema for the existing HotelDB_4.12 database.
-- Run this file in SSMS after importing HotelDB_4.12.sql. No existing table/data is changed.
USE [HotelDB];
GO
SET XACT_ABORT ON;
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET NUMERIC_ROUNDABORT OFF;

BEGIN TRY
    BEGIN TRANSACTION;

    IF OBJECT_ID(N'dbo.[User]', N'U') IS NULL
        THROW 51200, N'Khong tim thay dbo.User. Hay import HotelDB_4.12.sql truoc.', 1;
    IF NOT EXISTS (
        SELECT 1 FROM sys.columns
        WHERE object_id = OBJECT_ID(N'dbo.[User]')
          AND name = N'UserID' AND system_type_id = TYPE_ID(N'int') AND is_nullable = 0
    )
        THROW 51201, N'dbo.User.UserID phai la int NOT NULL.', 1;

    IF OBJECT_ID(N'dbo.Notification', N'U') IS NULL
    BEGIN
        CREATE TABLE dbo.Notification (
            NotificationID bigint IDENTITY(1,1) NOT NULL,
            Source varchar(10) NOT NULL,
            Category varchar(30) NOT NULL,
            Title nvarchar(200) NOT NULL,
            Body nvarchar(2000) NOT NULL,
            ActionPath nvarchar(300) NULL,
            CreatedByUserID int NULL,
            Status varchar(12) NOT NULL
                CONSTRAINT DF_Notification_Status DEFAULT ('published'),
            CreatedAt datetime2(3) NOT NULL
                CONSTRAINT DF_Notification_CreatedAt DEFAULT (SYSUTCDATETIME()),
            PublishedAt datetime2(3) NULL
                CONSTRAINT DF_Notification_PublishedAt DEFAULT (SYSUTCDATETIME()),
            EventKey varchar(160) NULL,
            CONSTRAINT PK_Notification PRIMARY KEY (NotificationID),
            CONSTRAINT FK_Notification_CreatedByUser FOREIGN KEY (CreatedByUserID)
                REFERENCES dbo.[User](UserID),
            CONSTRAINT CK_Notification_Source CHECK (Source IN ('automatic', 'manual')),
            CONSTRAINT CK_Notification_Status CHECK (Status IN ('draft', 'published', 'withdrawn')),
            CONSTRAINT CK_Notification_Title CHECK (LEN(LTRIM(RTRIM(Title))) > 0),
            CONSTRAINT CK_Notification_Body CHECK (LEN(LTRIM(RTRIM(Body))) > 0),
            CONSTRAINT CK_Notification_Category CHECK (LEN(LTRIM(RTRIM(Category))) > 0),
            CONSTRAINT CK_Notification_EventKey CHECK (EventKey IS NULL OR LEN(LTRIM(RTRIM(EventKey))) > 0)
        );
    END;

    IF OBJECT_ID(N'dbo.NotificationRecipient', N'U') IS NULL
    BEGIN
        CREATE TABLE dbo.NotificationRecipient (
            NotificationID bigint NOT NULL,
            UserID int NOT NULL,
            ReadAt datetime2(3) NULL,
            HiddenAt datetime2(3) NULL,
            CONSTRAINT PK_NotificationRecipient PRIMARY KEY (NotificationID, UserID),
            CONSTRAINT FK_NotificationRecipient_Notification FOREIGN KEY (NotificationID)
                REFERENCES dbo.Notification(NotificationID),
            CONSTRAINT FK_NotificationRecipient_User FOREIGN KEY (UserID)
                REFERENCES dbo.[User](UserID)
        );
    END;

    -- Durable observations allow the new notification module to reconcile business
    -- events without changing existing booking/payment/account tables or controllers.
    IF OBJECT_ID(N'dbo.NotificationEventState', N'U') IS NULL
    BEGIN
        CREATE TABLE dbo.NotificationEventState (
            EntityType varchar(20) NOT NULL,
            EntityID bigint NOT NULL,
            LastState nvarchar(200) NOT NULL,
            ObservedAt datetime2(3) NOT NULL
                CONSTRAINT DF_NotificationEventState_ObservedAt DEFAULT (SYSUTCDATETIME()),
            CONSTRAINT PK_NotificationEventState PRIMARY KEY (EntityType, EntityID)
        );
    END;

    -- Reject an incompatible pre-existing schema rather than pretending the migration succeeded.
    DECLARE @ExpectedColumns TABLE (
        TableName sysname, ColumnName sysname, TypeName sysname,
        MaxLength smallint, Nullable bit
    );
    INSERT INTO @ExpectedColumns VALUES
        (N'Notification',N'NotificationID',N'bigint',8,0),
        (N'Notification',N'Source',N'varchar',10,0),
        (N'Notification',N'Category',N'varchar',30,0),
        (N'Notification',N'Title',N'nvarchar',400,0),
        (N'Notification',N'Body',N'nvarchar',4000,0),
        (N'Notification',N'ActionPath',N'nvarchar',600,1),
        (N'Notification',N'CreatedByUserID',N'int',4,1),
        (N'Notification',N'Status',N'varchar',12,0),
        (N'Notification',N'CreatedAt',N'datetime2',7,0),
        (N'Notification',N'PublishedAt',N'datetime2',7,1),
        (N'Notification',N'EventKey',N'varchar',160,1),
        (N'NotificationRecipient',N'NotificationID',N'bigint',8,0),
        (N'NotificationRecipient',N'UserID',N'int',4,0),
        (N'NotificationRecipient',N'ReadAt',N'datetime2',7,1),
        (N'NotificationRecipient',N'HiddenAt',N'datetime2',7,1),
        (N'NotificationEventState',N'EntityType',N'varchar',20,0),
        (N'NotificationEventState',N'EntityID',N'bigint',8,0),
        (N'NotificationEventState',N'LastState',N'nvarchar',400,0),
        (N'NotificationEventState',N'ObservedAt',N'datetime2',7,0);

    IF EXISTS (
        SELECT 1 FROM @ExpectedColumns expected
        LEFT JOIN sys.columns actual
          ON actual.object_id = OBJECT_ID(N'dbo.' + QUOTENAME(expected.TableName))
         AND actual.name = expected.ColumnName
        WHERE actual.column_id IS NULL
           OR actual.system_type_id <> TYPE_ID(expected.TypeName)
           OR (expected.TypeName <> N'datetime2' AND actual.max_length <> expected.MaxLength)
           OR actual.is_nullable <> expected.Nullable
           OR (expected.TypeName = N'datetime2' AND actual.scale <> 3)
    ) OR COLUMNPROPERTY(OBJECT_ID(N'dbo.Notification'), N'NotificationID', 'IsIdentity') <> 1
        THROW 51202, N'Schema notification hien co khong tuong thich. Khong co du lieu nao bi thay doi.', 1;

    IF OBJECT_ID(N'dbo.PK_Notification', N'PK') IS NULL
       OR OBJECT_ID(N'dbo.PK_NotificationRecipient', N'PK') IS NULL
       OR OBJECT_ID(N'dbo.PK_NotificationEventState', N'PK') IS NULL
       OR OBJECT_ID(N'dbo.CK_Notification_Source', N'C') IS NULL
       OR OBJECT_ID(N'dbo.CK_Notification_Status', N'C') IS NULL
        THROW 51203, N'Thieu khoa chinh hoac rang buoc notification. Hay kiem tra schema hien co.', 1;

    IF EXISTS (
        SELECT 1 FROM (VALUES
            (N'FK_Notification_CreatedByUser', N'Notification', N'User'),
            (N'FK_NotificationRecipient_Notification', N'NotificationRecipient', N'Notification'),
            (N'FK_NotificationRecipient_User', N'NotificationRecipient', N'User')
        ) expected(Name, ParentTable, ReferencedTable)
        LEFT JOIN sys.foreign_keys actual
          ON actual.name = expected.Name
         AND actual.parent_object_id = OBJECT_ID(N'dbo.' + QUOTENAME(expected.ParentTable))
         AND actual.referenced_object_id = OBJECT_ID(N'dbo.' + QUOTENAME(expected.ReferencedTable))
        WHERE actual.object_id IS NULL OR actual.is_disabled = 1 OR actual.is_not_trusted = 1
    )
        THROW 51204, N'Thieu hoac vo hieu hoa lien ket notification. Hay kiem tra schema hien co.', 1;

    IF NOT EXISTS (SELECT 1 FROM sys.indexes
        WHERE object_id = OBJECT_ID(N'dbo.Notification') AND name = N'UX_Notification_EventKey')
        CREATE UNIQUE INDEX UX_Notification_EventKey
            ON dbo.Notification(EventKey) WHERE EventKey IS NOT NULL;

    IF EXISTS (SELECT 1 FROM sys.indexes
        WHERE object_id = OBJECT_ID(N'dbo.Notification') AND name = N'UX_Notification_EventKey'
          AND (is_unique = 0 OR has_filter = 0 OR is_disabled = 1))
        THROW 51205, N'Index chong thong bao trung khong tuong thich.', 1;

    IF NOT EXISTS (SELECT 1 FROM sys.indexes
        WHERE object_id = OBJECT_ID(N'dbo.Notification') AND name = N'IX_Notification_Published')
        CREATE INDEX IX_Notification_Published
            ON dbo.Notification(Status, PublishedAt DESC, NotificationID DESC)
            INCLUDE (Source, Category, Title);

    IF NOT EXISTS (SELECT 1 FROM sys.indexes
        WHERE object_id = OBJECT_ID(N'dbo.NotificationRecipient') AND name = N'IX_NotificationRecipient_Inbox')
        CREATE INDEX IX_NotificationRecipient_Inbox
            ON dbo.NotificationRecipient(UserID, ReadAt, NotificationID DESC)
            INCLUDE (HiddenAt) WHERE HiddenAt IS NULL;

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO
