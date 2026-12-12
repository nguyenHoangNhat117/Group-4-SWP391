-- Apply to the application database after online_room_party_pricing.sql and room lifecycle migrations.
SET NOCOUNT ON;
SET XACT_ABORT ON;

BEGIN TRY
    BEGIN TRANSACTION;

    DECLARE @whitespace nvarchar(24) = NCHAR(9) + NCHAR(10) + NCHAR(11) + NCHAR(12)
        + NCHAR(13) + NCHAR(133) + NCHAR(160) + NCHAR(5760)
        + NCHAR(8192) + NCHAR(8193) + NCHAR(8194) + NCHAR(8195) + NCHAR(8196) + NCHAR(8197)
        + NCHAR(8198) + NCHAR(8199) + NCHAR(8200) + NCHAR(8201) + NCHAR(8202)
        + NCHAR(8232) + NCHAR(8233) + NCHAR(8239) + NCHAR(8287) + NCHAR(12288);
    DECLARE @names TABLE (RoomTypeID int PRIMARY KEY, Name nvarchar(50) COLLATE Latin1_General_100_CI_AS);

    INSERT @names (RoomTypeID, Name)
    SELECT RoomTypeID, LTRIM(RTRIM(TRANSLATE(Name, @whitespace, REPLICATE(N' ', 24))))
    FROM dbo.RoomType WITH (TABLOCKX, HOLDLOCK);

    -- Collapse literal spaces without treating other Unicode characters as equivalent to a space.
    WHILE EXISTS (SELECT 1 FROM @names WHERE CHARINDEX(N'  ', Name COLLATE Latin1_General_100_BIN2) > 0)
        UPDATE @names SET Name = REPLACE(Name COLLATE Latin1_General_100_BIN2, N'  ', N' ');

    IF EXISTS (SELECT 1 FROM @names WHERE Name = N'')
        OR EXISTS (SELECT 1 FROM @names GROUP BY Name HAVING COUNT(*) > 1)
        THROW 51000, N'Tên hạng phòng bị trống hoặc trùng sau khi chuẩn hóa. Hãy sửa tên trước khi chạy lại.', 1;

    UPDATE rt SET Name = normalized.Name
    FROM dbo.RoomType rt JOIN @names normalized ON normalized.RoomTypeID = rt.RoomTypeID
    WHERE CONVERT(varbinary(100), rt.Name) <> CONVERT(varbinary(100), normalized.Name);

    IF NOT EXISTS (SELECT 1 FROM sys.key_constraints
                   WHERE parent_object_id = OBJECT_ID(N'dbo.RoomType') AND name = N'UQ_RoomType_Name')
    BEGIN
        ALTER TABLE dbo.RoomType ALTER COLUMN Name nvarchar(50) COLLATE Latin1_General_100_CI_AS NOT NULL;
        ALTER TABLE dbo.RoomType ADD CONSTRAINT UQ_RoomType_Name UNIQUE (Name);
    END;

    DECLARE @activeDefault sysname;
    SELECT @activeDefault = dc.name FROM sys.default_constraints dc
    JOIN sys.columns c ON c.object_id = dc.parent_object_id AND c.column_id = dc.parent_column_id
    WHERE dc.parent_object_id = OBJECT_ID(N'dbo.RoomType') AND c.name = N'IsActive';

    IF @activeDefault IS NOT NULL
    BEGIN
        DECLARE @dropDefault nvarchar(300) = N'ALTER TABLE dbo.RoomType DROP CONSTRAINT ' + QUOTENAME(@activeDefault);
        EXEC sys.sp_executesql @dropDefault;
    END;
    ALTER TABLE dbo.RoomType ADD CONSTRAINT DF_RoomType_IsActive DEFAULT (0) FOR IsActive;

    UPDATE dbo.RoomType
    SET MaxTotalGuests = Capacity + MaxChildren,
        ChildSurchargePerNight = CASE WHEN MaxChildren = 0 THEN 0 ELSE ChildSurchargePerNight END
    WHERE MaxTotalGuests <> Capacity + MaxChildren OR (MaxChildren = 0 AND ChildSurchargePerNight <> 0);

    UPDATE rt SET IsActive = 0 FROM dbo.RoomType rt
    WHERE rt.IsActive = 1 AND NOT EXISTS (
        SELECT 1 FROM dbo.Room r WHERE r.RoomTypeID = rt.RoomTypeID AND r.Status IN ('available','maintenance'));

    IF OBJECT_ID(N'dbo.CK_RoomType_SalePolicy', N'C') IS NULL
        ALTER TABLE dbo.RoomType WITH CHECK ADD CONSTRAINT CK_RoomType_SalePolicy CHECK (
            Description IS NOT NULL AND DATALENGTH(Description) BETWEEN 2 AND 500
            AND LEN(LTRIM(RTRIM(Description))) > 0
            AND PricePerNight BETWEEN 1 AND 100000000 AND PricePerNight = FLOOR(PricePerNight)
            AND Beds BETWEEN 1 AND 10 AND Capacity BETWEEN 1 AND 10
            AND MaxChildren BETWEEN 0 AND 5 AND MaxInfants BETWEEN 0 AND 4
            AND MaxTotalGuests = CONVERT(bigint, Capacity) + MaxChildren
            AND ChildSurchargePerNight BETWEEN 0 AND 100000000
            AND ChildSurchargePerNight = FLOOR(ChildSurchargePerNight)
            AND (MaxChildren > 0 OR ChildSurchargePerNight = 0));

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF XACT_STATE() <> 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
