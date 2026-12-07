package config;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.DriverPropertyInfo;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Logger;

/**
 * Tầng cấu hình (Config): Quản lý kết nối tới cơ sở dữ liệu MySQL thông qua JDBC thuần.
 * Hỗ trợ tự động nạp file .jar trong thư mục lib/ ngay cả khi chạy bằng nút Code Runner.
 */
public class DatabaseConnection {

    // Đường dẫn kết nối MySQL (Laragon mặc định chạy ở cổng 3306, database: hotel_management)
    private static final String DB_URL =
            "jdbc:mysql://localhost:3306/hotel_management?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh&useUnicode=true&characterEncoding=UTF-8";

    // Tài khoản đăng nhập MySQL (Laragon mặc định là "root", mật khẩu rỗng "")
    private static final String DB_USER = "root";
    private static final String DB_PASSWORD = "";

    private static volatile boolean driverLoaded = false;
    private static URLClassLoader jarClassLoader;

    /**
     * Mở và trả về một kết nối (Connection) mới tới MySQL.
     */
    public static Connection getConnection() throws SQLException {
        ensureDriverLoaded();
        return DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
    }

    /**
     * Đảm bảo MySQL Driver đã được nạp:
     * 1. Thử nạp trực tiếp từ Classpath (khi chạy bằng F5 / Run Java / run.bat).
     * 2. Nếu chưa có trong Classpath, tự tìm file .jar trong thư mục lib/ và nạp động.
     */
    private static synchronized void ensureDriverLoaded() throws SQLException {
        if (driverLoaded) {
            return;
        }

        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            driverLoaded = true;
            return;
        } catch (ClassNotFoundException ignored) {
            // Tiếp tục tìm file .jar trong thư mục lib/ bên dưới
        }

        try {
            List<URL> jarUrls = findLibJars();
            if (jarUrls.isEmpty()) {
                throw new SQLException(
                        "Không tìm thấy file mysql-connector-j.jar nào trong thư mục lib/!");
            }

            jarClassLoader = new URLClassLoader(
                    jarUrls.toArray(new URL[0]),
                    DatabaseConnection.class.getClassLoader());

            Class<?> driverClass = Class.forName("com.mysql.cj.jdbc.Driver", true, jarClassLoader);
            Driver realDriver = (Driver) driverClass.getDeclaredConstructor().newInstance();
            DriverManager.registerDriver(new DriverShim(realDriver));

            driverLoaded = true;
            System.out.println("==> Đã tự động nạp MySQL Driver từ thư mục lib/!");
        } catch (SQLException e) {
            throw e;
        } catch (Exception e) {
            throw new SQLException(
                    "Không thể nạp MySQL Driver từ thư mục lib/: " + e.getMessage(), e);
        }
    }

    /**
     * Tìm toàn bộ file .jar nằm trong thư mục lib/ (hoặc ../lib/ nếu chạy từ trong src/).
     */
    private static List<URL> findLibJars() throws Exception {
        List<URL> urls = new ArrayList<>();
        String[] candidateDirs = {"lib", "../lib"};

        for (String dirPath : candidateDirs) {
            File dir = new File(dirPath);
            if (dir.isDirectory()) {
                File[] files = dir.listFiles((d, name) -> name.toLowerCase().endsWith(".jar"));
                if (files != null) {
                    for (File file : files) {
                        urls.add(file.toURI().toURL());
                    }
                }
                if (!urls.isEmpty()) {
                    return urls;
                }
            }
        }
        return urls;
    }

    /**
     * Lớp bọc trung gian để DriverManager chấp nhận Driver được nạp từ thư mục lib/.
     */
    private static class DriverShim implements Driver {
        private final Driver delegate;

        DriverShim(Driver delegate) {
            this.delegate = delegate;
        }

        @Override
        public Connection connect(String url, Properties info) throws SQLException {
            ClassLoader previous = Thread.currentThread().getContextClassLoader();
            try {
                Thread.currentThread().setContextClassLoader(delegate.getClass().getClassLoader());
                return delegate.connect(url, info);
            } finally {
                Thread.currentThread().setContextClassLoader(previous);
            }
        }

        @Override
        public boolean acceptsURL(String url) throws SQLException {
            return delegate.acceptsURL(url);
        }

        @Override
        public DriverPropertyInfo[] getPropertyInfo(String url, Properties info) throws SQLException {
            return delegate.getPropertyInfo(url, info);
        }

        @Override
        public int getMajorVersion() {
            return delegate.getMajorVersion();
        }

        @Override
        public int getMinorVersion() {
            return delegate.getMinorVersion();
        }

        @Override
        public boolean jdbcCompliant() {
            return delegate.jdbcCompliant();
        }

        @Override
        public Logger getParentLogger() throws SQLFeatureNotSupportedException {
            return delegate.getParentLogger();
        }
    }
}
