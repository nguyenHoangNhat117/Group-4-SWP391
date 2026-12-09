package dao;

import db.DBContext;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import model.StaffNotification;

/** Standalone checks, following the project's isolated SQL Server integration-test style. */
public final class StaffNotificationIntegrationCheck {
    private static final NotificationDAO DAO = new NotificationDAO();
    private static int checks;
    private static String database;

    public static void main(String[] args) throws Exception {
        database = "StaffNotificationTest_" + UUID.randomUUID().toString().replace("-", "");
        if (!database.matches("StaffNotificationTest_[a-f0-9]{32}")) throw new IllegalStateException();
        String previous = System.getProperty("DB_URL");
        boolean keep = args.length == 1 && "--keep".equals(args[0]);
        boolean passed = false;
        try (Connection admin = new DBContext().getConnection()) {
            String url = admin.getMetaData().getURL().replaceAll("(?i)databaseName=[^;]*", "databaseName=" + database);
            if (!url.contains("databaseName=" + database)) throw new IllegalStateException("No isolated database URL");
            try (Statement statement = admin.createStatement()) { statement.execute("CREATE DATABASE [" + database + "]"); }
            try {
                System.setProperty("DB_URL", url);
                assertDatabase();
                schema();
                String migration = Files.readString(Path.of("src/main/resources/db/notification.sql"))
                        .replace("USE [HotelDB];", "USE [" + database + "];");
                for (int attempt = 0; attempt < 2; attempt++)
                    for (String batch : migration.split("(?im)^GO\\s*$")) if (!batch.isBlank()) execute(batch);
                scenarios();
                passed = true;
                System.out.println("PASS " + checks + " staff notification SQL/JDBC checks");
                if (keep) System.out.println("TEST_DATABASE=" + database);
            } finally {
                if (previous == null) System.clearProperty("DB_URL"); else System.setProperty("DB_URL", previous);
                if (!keep || !passed) {
                    try (Statement statement = admin.createStatement()) {
                        statement.execute("ALTER DATABASE [" + database + "] SET SINGLE_USER WITH ROLLBACK IMMEDIATE");
                        statement.execute("DROP DATABASE [" + database + "]");
                    }
                }
            }
        }
    }

    private static void schema() throws Exception {
        execute("CREATE TABLE dbo.[User](UserID int IDENTITY PRIMARY KEY,Username nvarchar(50) NOT NULL,Password nvarchar(255) NOT NULL,"
                + "Role nvarchar(20) NOT NULL,DisplayName nvarchar(100) NOT NULL,AccountStatus nvarchar(20) NOT NULL,"
                + "CreatedAt datetime2 NOT NULL DEFAULT SYSUTCDATETIME(),AccountVersion rowversion);"
                + "CREATE TABLE dbo.Customer(CustomerID int IDENTITY PRIMARY KEY,UserID int NULL,FirstName nvarchar(50),LastName nvarchar(50),"
                + "Email nvarchar(100),Phone nvarchar(20),Country nvarchar(50),Street nvarchar(100),City nvarchar(50),Avatar nvarchar(255));"
                + "INSERT dbo.[User](Username,Password,Role,DisplayName,AccountStatus) VALUES"
                + "('staff_one','fixture','staff',N'Nhân viên Một','active'),('staff_two','fixture','staff',N'Nhân viên Hai','active'),"
                + "('customer_one','fixture','customer',N'Khách Một','active'),('customer_two','fixture','customer',N'Khách Hai','active'),"
                + "('inactive','fixture','customer',N'Khách ngừng hoạt động','inactive'),('admin','fixture','admin',N'Quản trị','active'),"
                + "('no_profile','fixture','customer',N'Chưa có hồ sơ','active');"
                + "INSERT dbo.Customer(UserID) VALUES(3),(4),(5);");
    }

    private static void scenarios() throws Exception {
        equal(2, DAO.activeNotificationCustomers().size(), "eligible customers only");
        String key = UUID.randomUUID().toString();
        long id = DAO.createManualDraft(1, key, "maintenance", "Bảo trì", "Nội dung", false, Arrays.asList(3,3));
        equal(1, DAO.countManual(1,"draft",""), "one draft");
        equal(0, DAO.count(3,"all"), "draft hidden from customer");
        StaffNotification first = DAO.findManual(1,id);
        check(first.isDraft() && first.getRecipientCount()==1, "draft and deduplicated audience");
        check(DAO.findManual(2,id)==null, "other staff cannot read draft");
        equal(id, DAO.createManualDraft(1,key,"general","Retry","Retry",false,Collections.singleton(4)), "create retry is idempotent");
        equal(1, DAO.countManual(1,"all",""), "retry does not create duplicate");
        String initialVersion = first.getVersion();
        DAO.updateManualDraft(1,id,initialVersion,"utility","Nước sạch","Thông tin mới",false,Collections.singleton(4));
        StaffNotification changed = DAO.findManual(1,id);
        check(changed.getRecipientIds().equals(Collections.singleton(4)), "edit replaces selected recipients");
        expected(409, () -> DAO.updateManualDraft(1,id,initialVersion,"general","Stale","Stale",false,Collections.singleton(3)));
        expected(404, () -> DAO.publishManual(2,id,changed.getVersion()));
        expected(403, () -> DAO.publishManual(6,id,changed.getVersion()));
        DAO.publishManual(1,id,changed.getVersion());
        equal(1, DAO.countUnread(4), "published reaches selected account");
        equal(0, DAO.countUnread(3), "unselected account receives nothing");
        StaffNotification published = DAO.findManual(1,id);
        expected(409, () -> DAO.updateManualDraft(1,id,published.getVersion(),"general","Changed","Changed",false,Collections.singleton(3)));
        expected(409, () -> DAO.deleteManualDraft(1,id,published.getVersion()));
        check(DAO.markRead(4,id), "customer can read delivered notification");
        equal(1, DAO.findManual(1,id).getReadCount(), "staff sees read receipt");
        check(published.getVersion().equals(DAO.findManual(1,id).getVersion()), "read receipt does not invalidate withdrawal token");
        DAO.withdrawManual(1,id,published.getVersion());
        equal(0, DAO.count(4,"all"), "withdrawn hidden from customer");
        equal(1, DAO.findManual(1,id).getReadCount(), "withdraw retains read receipt");
        expected(409, () -> DAO.publishManual(1,id,DAO.findManual(1,id).getVersion()));

        long removable = draft("Xóa bản nháp",false,3);
        DAO.deleteManualDraft(1,removable,DAO.findManual(1,removable).getVersion());
        check(DAO.findManual(1,removable)==null, "draft deleted");
        equal(0, scalar("SELECT COUNT(*) FROM dbo.NotificationRecipient WHERE NotificationID="+removable), "draft recipients deleted atomically");
        expected(400, () -> DAO.createManualDraft(1,UUID.randomUUID().toString(),"general","Title","Body",false,Collections.emptyList()));
        for(int invalid : new int[]{1,5,6,7,999}) expected(409,
                () -> DAO.createManualDraft(1,UUID.randomUUID().toString(),"general","Title","Body",false,Arrays.asList(3,invalid)));
        expected(400, () -> DAO.createManualDraft(1,UUID.randomUUID().toString(),"unknown","Title","Body",false,Collections.singleton(3)));
        expected(400, () -> DAO.createManualDraft(1,UUID.randomUUID().toString(),"general","x".repeat(201),"Body",false,Collections.singleton(3)));
        expected(400, () -> DAO.createManualDraft(1,UUID.randomUUID().toString(),"general","Title","x".repeat(2001),false,Collections.singleton(3)));
        expected(400, () -> DAO.createManualDraft(1,UUID.randomUUID().toString(),"general"," ","Body",false,Collections.singleton(3)));

        long broadcast = draft("Gửi tất cả",true,3);
        equal(2, DAO.findManual(1,broadcast).getRecipientCount(), "all active recipients are frozen in draft");
        execute("INSERT dbo.[User](Username,Password,Role,DisplayName,AccountStatus) VALUES('later','fixture','customer',N'Khách đăng ký sau','active'); INSERT dbo.Customer(UserID) VALUES(8)");
        DAO.publishManual(1,broadcast,DAO.findManual(1,broadcast).getVersion());
        equal(0, DAO.count(8,"all"), "later account excluded from original audience");
        equal(2, DAO.findManual(1,broadcast).getRecipientCount(), "broadcast audience unchanged");

        long deactivate = draft("Kiểm tra khóa khách",false,3);
        execute("UPDATE dbo.[User] SET AccountStatus='inactive' WHERE UserID=3");
        expected(409, () -> DAO.publishManual(1,deactivate,DAO.findManual(1,deactivate).getVersion()));
        check(DAO.findManual(1,deactivate).isDraft(), "invalid recipient leaves draft intact");
        execute("UPDATE dbo.[User] SET AccountStatus='active' WHERE UserID=3");
        execute("UPDATE dbo.[User] SET AccountStatus='inactive' WHERE UserID=1");
        expected(403, () -> DAO.createManualDraft(1,UUID.randomUUID().toString(),"general","Title","Body",false,Collections.singleton(3)));
        execute("UPDATE dbo.[User] SET AccountStatus='active' WHERE UserID=1");

        long before = scalar("SELECT COUNT(*) FROM dbo.Notification");
        execute("CREATE TRIGGER dbo.TestRecipientFailure ON dbo.NotificationRecipient AFTER INSERT AS BEGIN THROW 51400,'Fixture recipient error',1; END");
        try {
            try { draft("Rollback",false,3); throw new AssertionError("Expected SQL failure"); }
            catch(java.sql.SQLException expected) { checks++; }
        } finally { execute("DROP TRIGGER dbo.TestRecipientFailure"); }
        equal(before,scalar("SELECT COUNT(*) FROM dbo.Notification"),"recipient error rolls back notification insert");

        String parallelKey = UUID.randomUUID().toString();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Long> create = () -> DAO.createManualDraft(1,parallelKey,"general","Parallel","Body",false,Collections.singleton(3));
            Future<Long> a=pool.submit(create), b=pool.submit(create);
            long parallel=a.get(); equal(parallel,b.get(),"parallel submit creates one draft");
            StaffNotification version=DAO.findManual(1,parallel);
            Callable<Boolean> edit=() -> { try { DAO.updateManualDraft(1,parallel,version.getVersion(),"general",UUID.randomUUID().toString(),"Body",false,Collections.singleton(3)); return true; }
                catch(NotificationDAO.ManualWriteException stale){ if(stale.getStatus()!=409)throw stale;return false; } };
            Future<Boolean> x=pool.submit(edit), y=pool.submit(edit);
            check(x.get()!=y.get(),"one simultaneous edit wins, one conflicts");
        } finally { pool.shutdownNow(); }
        long literal=draft("100%_ [literal]",false,3);
        equal(1,DAO.countManual(1,"draft","%_ [literal]"),"search treats wildcard characters literally");
        check(DAO.listManual(1,"all","",1,1).size()==1,"staff list paginates");
        check(DAO.findManual(6,literal)==null,"admin cannot read staff module data");
        execute("INSERT dbo.Notification(Source,Category,Title,Body,CreatedByUserID,Status,PublishedAt) VALUES('automatic','account',N'Auto',N'Auto',1,'published',SYSUTCDATETIME())");
        long auto=scalar("SELECT MAX(NotificationID) FROM dbo.Notification");
        check(DAO.findManual(1,auto)==null,"automatic notifications excluded");
        expected(404,()->DAO.withdrawManual(1,auto,"invalid"));
    }

    private static long draft(String title, boolean all, int user) throws Exception {
        return DAO.createManualDraft(1,UUID.randomUUID().toString(),"general",title,"Nội dung kiểm thử",all,Collections.singleton(user));
    }
    private static void assertDatabase() throws Exception {
        try(Connection connection=new DBContext().getConnection();Statement s=connection.createStatement();ResultSet r=s.executeQuery("SELECT DB_NAME()")) {
            if(!r.next()||!database.equals(r.getString(1)))throw new IllegalStateException("Refusing non-test database");
        }
    }
    private static void execute(String sql) throws Exception {
        assertDatabase();
        try(Connection c=new DBContext().getConnection();Statement s=c.createStatement()){s.execute(sql);}
    }
    private static long scalar(String sql) throws Exception {
        assertDatabase();
        try(Connection c=new DBContext().getConnection();Statement s=c.createStatement();ResultSet r=s.executeQuery(sql)){r.next();return r.getLong(1);}
    }
    private static void equal(long expected,long actual,String label){check(expected==actual,label+" expected="+expected+" actual="+actual);}
    private static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);checks++;}
    private interface Checked {void run()throws Exception;}
    private static void expected(int status,Checked action)throws Exception {
        try {action.run();throw new AssertionError("Expected status "+status);}
        catch(NotificationDAO.ManualWriteException ex){equal(status,ex.getStatus(),"rejected invalid operation");}
    }
}
