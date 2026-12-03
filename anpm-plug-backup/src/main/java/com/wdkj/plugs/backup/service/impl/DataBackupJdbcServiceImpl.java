package com.wdkj.plugs.backup.service.impl;

import com.jcraft.jsch.ChannelSftp;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.Session;
import com.jcraft.jsch.SftpException;
import com.wdkj.plugs.backup.dao.click.IDataBackupsClickMapper;
import com.wdkj.plugs.backup.dao.mysql.IDataBackupTableConfigDao;
import com.wdkj.plugs.backup.dao.mysql.IDataBackupsMapper;
import com.wdkj.plugs.backup.service.IDataBackupJdbcService;
import com.wdkj.plugs.backup.service.IDataBackupsService;
import com.wdkj.plugs.backup.util.BackShellUtil;
import com.wdkj.plugs.backup.util.ClickHouseUtil;
import com.wdkj.plugs.backup.util.OpenGaussUtil;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ISecretKeyService;
import com.wdkj.plugs.model.po.BackupTableConfig;
import com.wdkj.plugs.model.po.DBConfigPo;
import com.wdkj.plugs.model.po.DatabaseBackup;
import com.wdkj.plugs.utils.aes.AESUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StopWatch;
import org.zeroturnaround.zip.ZipUtil;
import ru.yandex.clickhouse.ClickHouseConnection;
import ru.yandex.clickhouse.ClickHouseStatement;
import ru.yandex.clickhouse.response.ClickHouseResultSet;

import java.io.*;
import java.sql.*;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;


@Service
public class DataBackupJdbcServiceImpl implements IDataBackupJdbcService {
    @Autowired
    private LocaleMessage localeMessage;

    @Autowired
    private ISecretKeyService secretKeyService;
    private static Logger logger = LoggerFactory.getLogger(DataBackupJdbcServiceImpl.class);
    //    // mysql相关配置
//    @Value("${spring.datasource.mysql.jdbcUrl}")
//    public String MYSQL_URL = null;
//    @Value("${spring.datasource.mysql.username}")
//    public String MYSQL_USERNAME = null;
//    @Value("${spring.datasource.mysql.password}")
//    public String MYSQL_PASSWORD = null;
    // clickHouse相关配置
    @Value("${spring.datasource.click.jdbcUrl}")
    public String CLICKHOUSE_URL = null;
    @Value("${spring.datasource.click.username}")
    public String CLICKHOUSE_USERNAME = null;
    @Value("${spring.datasource.click.password}")
    public String CLICKHOUSE_PASSWORD = null;
    // 文件存储目录
    @Value("${anpm.backup-path:/temp/file}")
    public String backupPath = "";

    // gauss相关配置
    @Value("${spring.datasource.gauss.jdbcUrl}")
    public String GAUSS_URL = null;
    @Value("${spring.datasource.gauss.username}")
    public String GAUSS_USERNAME = null;
    @Value("${spring.datasource.gauss.password}")
    public String GAUSS_PASSWORD = null;


    @Value("${anpm.backup.data.clickhouse.export-time:#{500000}}")
    private Integer backupDataExportTime;

    @Value("${anpm.backup.data.mysql.export-time:#{100000}}")
    private Integer backupDataMysqlExportTime;

    @Value("${anpm.monitor-timeout:3600000}")
    private int timeout;

    @Autowired
    private IDataBackupTableConfigDao dataBackupTableConfigDao;
    @Autowired
    private IDataBackupsMapper dataBackupsMapper;
    @Autowired
    private IDataBackupsClickMapper dataBackupsClickMapper;
    @Autowired
    private IDataBackupsService dataBackupsService;
    private Statement statement;
    private ClickHouseStatement clickStatement;
    private String mysqlDatabase;
    private Integer tableSize = 0;
    private List<String> clickHouseTableNameList = null;
    private Double compleateNum;
    private String mysqlFileName = "";
    private String zipFileName = "";
    private File generatedZipFile;
    private Map<String, String> percentMap = new HashMap<String, String>();// 存储备份进度值

    @Override
    public Result<?> backup(String startTime, String endTime, String dateValue, String serverIp, String serverUserName,
                            String serverPassword, String serverDestDir, Integer type, DatabaseBackup backup) throws Exception {
        FileOutputStream mysqlOutputStream = null;
        FileOutputStream clickHouseOutputStream = null;
        Session conn = null;

        try {
            String dirName = backupPath;
            logger.info("save backupPath =: " + dirName);
            File file = new File(dirName);
            if (!file.exists()) {
                boolean res = file.mkdir();
                if (!res) {
                    logger.info("Unable to create temp dir: " + file.getAbsolutePath());
                    throw new IOException("Unable to create temp dir: " + file.getAbsolutePath());
                }
            }
            // write the sql file out
            String dateTimeStr = new SimpleDateFormat("yyyyMMddHHmmss").format(new Date());
            File sqlFolder = new File(dirName + SLASH + dateTimeStr);
            if (!sqlFolder.exists()) {
                boolean res = sqlFolder.mkdir();
                if (!res) {
                    throw new IOException(": Unable to create temp dir: " + file.getAbsolutePath());
                }
            }
            //保存clickhouse文件
            File clickHouseSqlFolder = new File(dirName + SLASH + dateTimeStr + "/clickHouse");
            if (!clickHouseSqlFolder.exists()) {
                boolean res = clickHouseSqlFolder.mkdir();
                if (!res) {
                    throw new IOException(": Unable to create temp dir: " + clickHouseSqlFolder.getAbsolutePath());
                }
            }
            //保存mysql文件
            File mysqlSqlFolder = new File(dirName + SLASH + dateTimeStr + "/openGauss");
            if (!mysqlSqlFolder.exists()) {
                boolean res = mysqlSqlFolder.mkdir();
                if (!res) {
                    throw new IOException(": Unable to create temp dir: " + mysqlSqlFolder.getAbsolutePath());
                }
            }
            // 获得clickHouse所有的表名
            Result<?> tabResult = getClickHouseTabNameList();
            if (tabResult.getCode() != MessageEnum.SUCCESS.code()) {
                return tabResult;
            }
            // 创建clickHouse的脚本
            Result<?> clickResult = createClickHouseSql(startTime, endTime, dateValue, clickHouseSqlFolder, dateTimeStr);
            if (clickResult.getCode() != MessageEnum.SUCCESS.code()) {
                return clickResult;
            }
            // 创建mysql的脚本
            Result<?> mysqlResult = createMysql(startTime, endTime, dateValue, mysqlSqlFolder, dateTimeStr);
            if (mysqlResult.getCode() != MessageEnum.SUCCESS.code()) {
                return mysqlResult;
            }
            // zip the file
            zipFileName = dirName + SLASH + dateTimeStr + "_anmp.zip";
            generatedZipFile = new File(zipFileName);
            ZipUtil.pack(sqlFolder, generatedZipFile);
            String absolutePath = sqlFolder.getAbsolutePath();
            // clear the generated temp files
            clearTempFiles(true);
            backup.setTaskId(dateValue);
            backup.setCreateTime(new Date());
            // String path = filePath + fileName;
            backup.setFilePath(zipFileName);
            backup.setServerIp(serverIp);
            backup.setServerUserName(secretKeyService.enAnddeByServer(serverUserName, 1));
            backup.setServerPassword(secretKeyService.enAnddeByServer(serverPassword, 1));
            backup.setServerDestdir(serverDestDir);
            backup.setType(type);
            File file2 = new File(zipFileName);
            if (file2.exists()) {
                backup.setFileSize(file2.length());
                if (type != null && type == 1) {
                    backup.setFilePath(serverDestDir + File.separator + dateTimeStr + "_anmp.zip");
                    // 表示备份到远程服务器
                    if (StringUtils.isAnyBlank(serverIp, serverUserName, serverPassword, serverDestDir)) {
                        return new Result<>(MessageEnum.PARAMETER_ERROR);
                    } else {
                        /*conn = new ch.ethz.ssh2.Connection(serverIp);
                        conn.connect();
                        boolean isAuthenticated = conn.authenticateWithPassword(serverUserName,
                                AESUtil.aesDecrypt(serverPassword, AESUtil.key_pwd));
                        if (isAuthenticated == false) {
                            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.AFFTCTTS"));
                        }
                        session = conn.openSession();
                        session.execCommand("mkdir -p " + serverDestDir);
                        */
                        String realServerPassword = AESUtil.aesDecrypt(serverPassword, AESUtil.key_pwd);
                        BackShellUtil shell = new BackShellUtil(serverIp, serverUserName, realServerPassword, 22, timeout);
                        conn = shell.connect();
                        if (null == conn) {
                            throw new IOException(localeMessage.getMessage("backup.FTCTTFSACNLD"));
                        }
                        shell.execCommand(conn, "mkdir -p " + serverDestDir);
                        uploadFile(absolutePath + "_anmp.zip", serverDestDir, conn);
                        /*SCPClient client = new SCPClient(conn);
                        // 本地文件scp到远程目录
                        client.put(zipFileName, serverDestDir);*/
                    }
                    // 删除本地文件
                    file2.delete();
                }
                backup.setStatus("1"); //成功
                if (dataBackupsService.updateBaseBackupsById(backup) == 0) {
                    dataBackupsService.insert(backup);
                }
            }
            File unzipFile = new File(dirName + SLASH + dateTimeStr);
            if (unzipFile.exists()) {
                // 获取目录中的所有文件和子目录
                deleteDirectory(unzipFile);
            }
            LogContent data = new LogContent();
            data.setName(backup.getFilePath());
            return new Result<>(MessageEnum.SUCCESS_ACTION, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception throwable) {
            logger.error("### Export error = > ", throwable);
            throw throwable;
//            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.BackupError") + throwable.getMessage());
        } catch (Error error) {
            logger.error("### Export error = > ", error);
            throw error;
//            logger.error("### Export erro={}", error);
//            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.IMRBFPITPRM"));
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
            if (null != mysqlOutputStream) {
                try {
                    mysqlOutputStream.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
            if (null != clickHouseOutputStream) {
                try {
                    clickHouseOutputStream.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }

    }


    // 创建mysql的脚本
    public Result<?> createMysql(String startTime, String endTime, String dateValue, File sqlFolder, String dateTimeStr) throws Exception {
        Connection connection = null;
        Result<?> sqlResult = null;
        try {
            mysqlDatabase = findMysqlDBName(GAUSS_URL);// 获得数据库名称和地址
            String driverName = "";
            connection = OpenGaussUtil.connectWithURL(GAUSS_USERNAME, GAUSS_PASSWORD, GAUSS_URL, driverName);
            statement = connection.createStatement(ResultSet.TYPE_SCROLL_INSENSITIVE, ResultSet.CONCUR_UPDATABLE);
            // 获得导出mysql的脚本
            sqlResult = exportMysqlToSql(startTime, endTime, dateValue, sqlFolder, dateTimeStr);
        } catch (Exception e) {
            logger.error("### createMysql error={}", e.getMessage());
            throw e;
//            return new Result<>(MessageEnum.FAIL, "createMysql is error:" + e.getMessage());
        } finally {
            if (null != statement) {
                try {
                    statement.close();
                } catch (SQLException e) {
                    e.printStackTrace();
                    throw e;
                }
            }
            if (null != connection) {
                try {
                    connection.close();
                } catch (SQLException e) {
                    e.printStackTrace();
                    throw e;
                }
            }
        }
        return sqlResult;
    }

    // 创建clickHouse的脚本
    @SuppressWarnings("deprecation")
    public Result<?> createClickHouseSql(String startTime, String endTime, String dateValue, File sqlFolder, String dateTimeStr) {
        StopWatch clock = new StopWatch();
        clock.start(localeMessage.getMessage("backup.SGCS"));
        ClickHouseConnection connection = null;
        Result<?> sqlResult = null;
        try {
            DBConfigPo dbConfig = getClickHouseConfig();
            connection = ClickHouseUtil.connect(dbConfig);
            clickStatement = connection.createClickHouseStatement();
            // 获得导出click的脚本
            sqlResult = exportClickHouseToSql(startTime, endTime, dateValue, sqlFolder, dateTimeStr);
        } catch (Exception e) {
            logger.error("### createClickHouseSql erro={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, "createClickHouseSql is error:" + e.getMessage());
        } finally {
            if (null != clickStatement) {
                try {
                    clickStatement.close();
                } catch (SQLException e) {
                    e.printStackTrace();
                }
            }
            if (null != connection) {
                try {
                    connection.close();
                } catch (SQLException e) {
                    e.printStackTrace();
                }
            }
        }
        clock.stop();
        logger.info(clock.prettyPrint());
        return sqlResult;
    }


    /**
     * 删除目录中的所有文件和子目录
     *
     * @param directory
     * @return
     */
    public boolean deleteDirectory(File directory) {
        if (!directory.exists()) {
            return true;
        }
        File[] files = directory.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isDirectory()) {
                    deleteDirectory(file); // 递归删除子目录
                } else {
                    file.delete(); // 删除文件
                }
            }
        }
        return directory.delete(); // 删除目录本身
    }

    public void uploadFile(String directory, String uploadFile, Session session) {
        try {
            // 打开channelSftp
            ChannelSftp channelSftp = (ChannelSftp) session.openChannel("sftp");
            // 远程连接
            channelSftp.connect();
            // 创建一个文件名称问uploadFile的文件
            File file = new File(directory);
            // 将文件进行上传(sftp协议)
            // 将本地文件名为src的文件上传到目标服务器,目标文件名为dst,若dst为目录,则目标文件名将与src文件名相同.
            // 采用默认的传输模式:OVERWRITE
            /*channelSftp.put(new FileInputStream(file),uploadFile, ChannelSftp.OVERWRITE);*/
            channelSftp.put(directory, uploadFile);

            // 切断远程连接
            channelSftp.exit();
            System.out.println("2、" + file.getName() + localeMessage.getMessage("backup.FUS"));
        } catch (JSchException e) {
            logger.error("上传文件失败 , error => " ,e );
        } catch (SftpException e) {
            logger.error("上传文件失败 , error => " ,e );
        }

    }

    // 获得clickHouse所有的表名
    private Result<?> getClickHouseTabNameList() {
        Connection connection = null;
        try {
            DBConfigPo dbConfig = getClickHouseConfig();
            connection = ClickHouseUtil.connect(dbConfig);
            statement = connection.createStatement();
            ResultSet rs = statement.executeQuery(
                    "select table as \"tableName\" from system.parts where `table` not like '%_log'  group by table order by `table`  ASC ");
            /*ResultSet rs = statement.executeQuery(
                    "select table as \"tableName\" from system.parts group by table order by `table`  ASC ");*/
            clickHouseTableNameList = new LinkedList<>();
            while (rs.next()) {
                if (!rs.getString(1).contains(".inner_id.")) {
                    clickHouseTableNameList.add(rs.getString(1));
                }
            }
            //因为如果clickhouse的表没有数据，表名查询不出来，所以暂时把没有用的表默认加进去
//            clickHouseTableNameList.add("snmp_day");
//            clickHouseTableNameList.add("snmp_delay_loss");
//            clickHouseTableNameList.add("snmp_delay_loss_day");
//            clickHouseTableNameList.add("snmp_memory");

            List<BackupTableConfig> tables = dataBackupTableConfigDao.list();
            tableSize = clickHouseTableNameList.size() + tables.size();
            tableSize += 1;// 加1的目的是因为即使100%进度后，前台也要等几秒才能成功，用户体验不好，在前台加载成功，把进度改为100%
        } catch (Exception e) {
            logger.error("### getClickHouseTabNameList erro={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, "createMysql is error:" + e.getMessage());
        } finally {
            if (null != statement) {
                try {
                    statement.close();
                } catch (SQLException e) {
                    e.printStackTrace();
                }
            }
            if (null != connection) {
                try {
                    connection.close();
                } catch (SQLException e) {
                    e.printStackTrace();
                }
            }
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * 从jdbcUrl中提取数据库名
     *
     * @param jdbcUrl
     * @return
     */
    private String findMysqlDBName(String jdbcUrl) {
        String dbName = "";
        if (jdbcUrl.indexOf(QUESTION_MARK) < 0) {
            int s = jdbcUrl.lastIndexOf(SLASH) + 1;
            int e = jdbcUrl.length() - 1;
            dbName = jdbcUrl.substring(s, e);
        } else {
            String tempUrl = jdbcUrl.substring(0, jdbcUrl.lastIndexOf(QUESTION_MARK));
            int s = tempUrl.lastIndexOf(SLASH) + 1;
            int e = tempUrl.length();
            dbName = tempUrl.substring(s, e);
        }

        return dbName;
    }

    private DBConfigPo getClickHouseConfig() {
        DBConfigPo db = new DBConfigPo();
        String dbUrl = CLICKHOUSE_URL;
        int index = dbUrl.lastIndexOf(SLASH);
        db.setDbUrl(dbUrl.substring(0, index));
        db.setDataBase(dbUrl.substring(index + 1, dbUrl.length()));
        db.setUser(CLICKHOUSE_USERNAME);
        db.setPassword(CLICKHOUSE_PASSWORD);
        return db;
    }

    /**
     * 导出mysql所有表的结构和数据
     *
     * @return String
     * @throws SQLException exception
     */
    private Result<?> exportMysqlToSql222(String startTime, String endTime, String dateValue, File sqlFolder, String dateTimeStr) throws SQLException {
        String dirName = backupPath;
        logger.info("save backupPath =: " + dirName);
        //直接写入文件
        if (!sqlFolder.exists()) {
            boolean res = sqlFolder.mkdir();
            if (!res) {
                try {
                    throw new IOException(": Unable to create temp dir: " + sqlFolder.getAbsolutePath());
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
        String mysqlFileName = getMySqlFilename(dateTimeStr);// 获得clickhouse文件名
        File file = new File(sqlFolder + SLASH + mysqlFileName);

        try (FileOutputStream mysqlOutputStream = new FileOutputStream(file, true);
             OutputStreamWriter osw = new OutputStreamWriter(mysqlOutputStream, "UTF-8");) {
            StringBuilder sql = new StringBuilder();
//			sql.append("--");
//			sql.append("\n-- Generated by admin");
//			sql.append("\n-- Date: ").append(new SimpleDateFormat("d-M-Y H:m:s").format(new Date()));
//			sql.append("\n--");

            // these declarations are extracted from HeidiSQL
//			sql.append("\n\n/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;");
//			sql.append("\n/*!40101 SET NAMES utf8 */;");
//			sql.append("\n/*!50503 SET NAMES utf8mb4 */;");
//			sql.append("\n/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;");
//			sql.append("\n/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;");
            List<BackupTableConfig> tables = dataBackupTableConfigDao.list(); // MysqlUtil.getAllTables(database,statement);
            for (BackupTableConfig s : tables) {
                try {
                    StringBuilder current = new StringBuilder();
                    String createSql = "";
                    try {
                        createSql = getTableInsertStatement(s.getName(), osw, true);
                    } catch (SQLException e) {
                        logger.error("mysql【{}】表不存在！", s.getName());
                        compleateNum++;
                        Double value = compleateNum / tableSize * 100;
                        percentMap.put(dateValue, String.format("%.2f", value));
                        continue;
                    }

                    current.append(createSql);
                    if ("spring_session".equals(s.getName()) || "spring_session_attributes".equals(s.getName())) {
                        compleateNum++;
                        Double value = compleateNum / tableSize * 100;
                        percentMap.put(dateValue, String.format("%.2f", value));
                        continue;
                    }
                    current.append(getDataInsertStatement(s, startTime, endTime, osw));
                    compleateNum++;
                    Double value = compleateNum / tableSize * 100;
                    percentMap.put(dateValue, String.format("%.2f", value));
//					osw.append(current);
//					current=new StringBuilder();
                } catch (Exception e) {
                    e.printStackTrace();
                    logger.error("error: {}", s.getName());
                    return new Result<>(MessageEnum.FAIL, "exportMysqlToSql is error:" + e.getMessage());
                }
            }
            StringBuffer sqlEnd = new StringBuffer();
//			sqlEnd.append("\n/*!40101 SET SQL_MODE=IFNULL(@OLD_SQL_MODE, '') */;");
//			sqlEnd.append(
//					"\n/*!40014 SET FOREIGN_KEY_CHECKS=IF(@OLD_FOREIGN_KEY_CHECKS IS NULL, 1, @OLD_FOREIGN_KEY_CHECKS) */;");
//			sqlEnd.append("\n/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;");
            osw.append(sqlEnd);
        } catch (FileNotFoundException e) {
            e.printStackTrace();
        } catch (UnsupportedEncodingException e) {
            e.printStackTrace();
        } catch (IOException e) {
            e.printStackTrace();
        }

        return new Result<>(MessageEnum.SUCCESS, sqlFolder + SLASH + mysqlFileName);

    }

    /**
     * 导出mysql所有表的结构和数据
     *
     * @return String
     * @throws SQLException exception
     */
    private Result<?> exportMysqlToSql(String startTime, String endTime, String dateValue, File sqlFolder, String dateTimeStr) throws SQLException, IOException, ParseException {
        String dirName = backupPath;
        logger.info("save backupPath =: " + dirName);
        //直接写入文件
        if (!sqlFolder.exists()) {
            boolean res = sqlFolder.mkdir();
            if (!res) {
                try {
                    throw new IOException(": Unable to create temp dir: " + sqlFolder.getAbsolutePath());
                } catch (IOException e) {
                    e.printStackTrace();
                    throw e;
                }
            }
        }
        if (Objects.isNull(compleateNum)) {
            compleateNum = 0.00;
        }
        /*String mysqlFileName = getMySqlFilename(dateTimeStr);// 获得clickhouse文件名
        File file = new File(sqlFolder + SLASH + mysqlFileName);

        try (FileOutputStream mysqlOutputStream = new FileOutputStream(file, true);
             OutputStreamWriter osw = new OutputStreamWriter(mysqlOutputStream, "UTF-8");) {
            StringBuilder sql = new StringBuilder();*/
        //保存视图及函数
        // 获取gauss所有的函数
        List<Map<String, Object>> allGaussFunc = dataBackupsMapper.getAllGaussFunc();
        for (Map<String, Object> gaussFunc : allGaussFunc) {
            String ddlSql = (String) gaussFunc.get("ddlsql");
            // 处理创建语句，保留以 "CREATE" 开头至 "$function$;" 结尾的内容
            String processedContent = extractFunctionContent(ddlSql);
            // 将处理后的内容替换到 allGaussFunc 对象中
            gaussFunc.put("processedContent", processedContent);
        }
        // 获取gauss所有的视图
        List<Map<String, Object>> allGaussView = dataBackupsMapper.getAllGaussView();
        // 生成openGauss视图 SQL 脚本
        String sqlViewsScript = generateViewsSqlScript(allGaussView);
        // 生成openGauss函数 SQL 脚本
        String sqlFuncScript = generateFuncsSqlScript(allGaussFunc);
        // 将openGauss 函数SQL 脚本写入文件
        writeSqlToFile(sqlFolder + File.separator, "1_gauss_funcs.sql", sqlFuncScript);
        // 将openGauss 视图SQL 脚本写入文件
        writeSqlToFile(sqlFolder + File.separator, "1_gauss_views.sql", sqlViewsScript);

        List<BackupTableConfig> tables = dataBackupTableConfigDao.list(); // MysqlUtil.getAllTables(database,statement);
        for (BackupTableConfig s : tables) {
            String tabName = s.getName();
            try {
                Long tableDataCunt = getDataCountInsertStatement(s, startTime, endTime);
                logger.info("myqsql表名" + s.getName() + "数量" + tableDataCunt);
                if (tableDataCunt > 0) {
                    long baseNum = backupDataMysqlExportTime.longValue();
                    long multiple = tableDataCunt / baseNum;
                    long remainder = tableDataCunt % baseNum;
                    long startNum = 0;
                    if (multiple > 0) {
                        for (long i = 0; i < multiple; i++) {
                            String mysqlFileName = getNewMySqlFilename(dateTimeStr, tabName, i);// 获得clickhouse文件名
                            //生成对应表clickHouse文件
                            File file = new File(sqlFolder + SLASH + mysqlFileName);
                            try (FileOutputStream clickHouseOutputStream = new FileOutputStream(file, true); OutputStreamWriter osw = new OutputStreamWriter(clickHouseOutputStream, "UTF-8");) {
                                StringBuilder sql = new StringBuilder();
                                osw.write(sql.toString());
                                StringBuilder sbTable = new StringBuilder();
                                /*sbTable.append(getClickCreateTableSql(tabName));*/
                                sbTable.append(getTableInsertStatement(s.getName(), osw, i == 0));
                                osw.write(sbTable.toString());

                                StringBuilder sb = new StringBuilder();
                                startNum = (i) * baseNum;
                                /*sb.append(handleClickHouseData(tabName, startTime, endTime,startNum,baseNum));*/
                                sb.append(getDataInsertStatement(s, startTime, endTime, osw, startNum, baseNum));
                                /*logger.info("myqsql表名"+tabName + "数量开始"+startNum+"导出数量"+baseNum);*/
                                osw.write(sb.toString());
                            } catch (FileNotFoundException e) {
                                e.printStackTrace();
                                throw e;
//                                return new Result<>(MessageEnum.FAIL, MessageEnum.FAIL.lable());
                            } catch (IOException e) {
                                e.printStackTrace();
                                throw e;
//                                return new Result<>(MessageEnum.FAIL, MessageEnum.FAIL.lable());
                            }
                        }
                    }
                    if (remainder > 0) {
                        String mysqlFileName = getNewMySqlFilename(dateTimeStr, tabName, multiple);// 获得clickhouse文件名
                        //生成对应表clickHouse文件
                        File file = new File(sqlFolder + SLASH + mysqlFileName);
                        try (FileOutputStream clickHouseOutputStream = new FileOutputStream(file, true); OutputStreamWriter osw = new OutputStreamWriter(clickHouseOutputStream, "UTF-8");) {
                            StringBuilder sql = new StringBuilder();
                            osw.write(sql.toString());
                            StringBuilder sbTable = new StringBuilder();
                            /*sbTable.append(getClickCreateTableSql(tabName));*/
                            sbTable.append(getTableInsertStatement(s.getName(), osw, multiple == 0));
                            osw.write(sbTable.toString());

                            startNum = multiple * baseNum;
                            StringBuilder sb = new StringBuilder();
                            sb.append(getDataInsertStatement(s, startTime, endTime, osw, startNum, remainder));
                            /*sb.append(handleClickHouseData(tabName, startTime, endTime,startNum,remainder));*/
                            /*logger.info("myqsql表名"+tabName + "数量开始"+startNum+"导出数量"+remainder);*/
                            osw.write(sb.toString());
                        } catch (FileNotFoundException e) {
                            e.printStackTrace();
                            throw e;
//                            return new Result<>(MessageEnum.FAIL, MessageEnum.FAIL.lable());
                        } catch (IOException e) {
                            e.printStackTrace();
                            throw e;
//                            return new Result<>(MessageEnum.FAIL, MessageEnum.FAIL.lable());
                        }
                    }
                } else {
                    String mysqlFileName = getNewMySqlFilename(dateTimeStr, tabName, 0L);// 获得clickhouse文件名
                    //生成对应表clickHouse文件
                    File file = new File(sqlFolder + SLASH + mysqlFileName);
                    try (FileOutputStream clickHouseOutputStream = new FileOutputStream(file, true); OutputStreamWriter osw = new OutputStreamWriter(clickHouseOutputStream, "UTF-8");) {
                        StringBuilder sql = new StringBuilder();
                        osw.write(sql.toString());
                        /*logger.info("myqsql表名"+tabName + "导出数量0");*/
                        StringBuilder sbTable = new StringBuilder();
                        /*sbTable.append(getClickCreateTableSql(tabName));*/
                        sbTable.append(getTableInsertStatement(s.getName(), osw, true));
                        osw.write(sbTable.toString());
                    } catch (FileNotFoundException e) {
                        e.printStackTrace();
                        throw e;
//                        return new Result<>(MessageEnum.FAIL, MessageEnum.FAIL.lable());
                    } catch (IOException e) {
                        e.printStackTrace();
                        throw e;
//                        return new Result<>(MessageEnum.FAIL, MessageEnum.FAIL.lable());
                    }
                }
                compleateNum++;
                Double value = 0.0;
                if (compleateNum >= tableSize) {
                    value = 99.99;
                } else {
                    value = compleateNum / tableSize * 100;
                }
                percentMap.put(dateValue, String.format("%.2f", value));
            } catch (Exception e) {
                e.printStackTrace();
                throw e;
//                return new Result<>(MessageEnum.FAIL, "exportMysqlToSql is error:" + e.getMessage());
            }
                /*try {
                    StringBuilder current = new StringBuilder();
                    String createSql = "";
                    try {
                        createSql = getTableInsertStatement(s.getName(), osw);
                    } catch (SQLException e) {
                        logger.error("mysql【{}】表不存在！", s.getName());
                        compleateNum++;
                        Double value = compleateNum / tableSize * 100;
                        percentMap.put(dateValue, String.format("%.2f", value));
                        continue;
                    }

                    current.append(createSql);
                    if ("spring_session".equals(s.getName()) || "spring_session_attributes".equals(s.getName())) {
                        compleateNum++;
                        Double value = compleateNum / tableSize * 100;
                        percentMap.put(dateValue, String.format("%.2f", value));
                        continue;
                    }
                    current.append(getDataInsertStatement(s, startTime, endTime, osw));
                    compleateNum++;
                    Double value = 0.0;
                    if(compleateNum >= tableSize){
                        value = 99.99;
                    }else{
                        value = compleateNum / tableSize * 100;
                    }
                    percentMap.put(dateValue, String.format("%.2f", value));

                } catch (Exception e) {
                    e.printStackTrace();
                    logger.error("error: {}", s.getName());
                    return new Result<>(MessageEnum.FAIL, "exportMysqlToSql is error:" + e.getMessage());
                }*/
        }
            /*StringBuffer sqlEnd = new StringBuffer();
            osw.append(sqlEnd);
        } catch (FileNotFoundException e) {
            e.printStackTrace();
        } catch (UnsupportedEncodingException e) {
            e.printStackTrace();
        } catch (IOException e) {
            e.printStackTrace();
        }*/

        return new Result<>(MessageEnum.SUCCESS, sqlFolder);

    }


    /**
     * 生成insert语句
     *
     * @return String generated SQL insert
     * @throws SQLException   exception
     * @throws ParseException
     */
    private String getDataInsertStatement(BackupTableConfig backup, String startTime, String endTime, OutputStreamWriter osw, Long startNum, Long limitNum)
            throws SQLException, ParseException {

        // 1:timeStamp 2：datetime 3:noTime
        String table = backup.getName();
        StringBuilder tableColumn = new StringBuilder();
        StringBuffer sqlScript = new StringBuffer();
        Integer configType = backup.getConfigType();
        if (configType == null) {
            configType = 2;
        }

        sqlScript.append("select * from ").append(table).append(" ");

        if (!StringUtils.isEmpty(startTime) && !StringUtils.isEmpty(endTime)
                && !StringUtils.isEmpty(backup.getTimeFormat())) {
            if (configType == FIGURE_2) {
                if (TIME_STAMP.equalsIgnoreCase(backup.getTimeFormat())) {
                    SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                    Date tempStartTime = sdf.parse(startTime);
                    Date tempEndTime = sdf.parse(endTime);
                    if (STAT_LINK_DAY.equals(table)) {
                        sqlScript.append(" where ").append("day").append(" >= ").append(startTime.substring(0, 10).replace("-", ""));
                        sqlScript.append(" and  ").append("day").append(" <= ").append(endTime.substring(0, 10).replace("-", ""));
                        sqlScript.append(" order by  ").append("day").append(" desc limit " + startNum + "," + limitNum + " ");
                    } else if (LOG_BROKEN_EVENT.equals(table)
                            || "log_degradation_event".equals(table)
                            || "log_lose_de_event".equals(table)) {
                        sqlScript.append(" where ").append("last_active_ts").append(" >= ").append(tempStartTime.getTime() / 1000);
                        sqlScript.append(" and  ").append("start_ts").append(" <= ").append(tempEndTime.getTime() / 1000);
                        sqlScript.append(" order by  ").append(backup.getOrderBy()).append(" desc limit " + startNum + "," + limitNum + " ");
                    } else {
                        sqlScript.append(" where ").append(backup.getOrderBy()).append(" >= ").append(tempStartTime.getTime() / 1000);
                        sqlScript.append(" and  ").append(backup.getOrderBy()).append(" <= ").append(tempEndTime.getTime() / 1000);
                        sqlScript.append(" order by  ").append(backup.getOrderBy()).append(" desc limit " + startNum + "," + limitNum + " ");
                    }

                } else if (DATE_TIME.equals(backup.getTimeFormat())) {
                    sqlScript.append(" where ").append(backup.getOrderBy()).append(" >= '").append(startTime);
                    sqlScript.append("' and  ").append(backup.getOrderBy()).append(" <= '").append(endTime);
                    sqlScript.append("' order by  ").append(backup.getOrderBy()).append(" desc limit " + startNum + "," + limitNum + " ");
                }
            } else {
                sqlScript.append(" order by  ").append(backup.getOrderBy()).append(" desc limit " + startNum + "," + limitNum + " ");
            }

        } else {
            sqlScript.append(" order by  ").append(backup.getOrderBy()).append(" desc limit " + startNum + "," + limitNum + " ");
        }
        try {
            ResultSet rs = statement.executeQuery(sqlScript.toString());
            rs.last();
            long rowCount = rs.getRow();
            if (rowCount <= 0) {
                return tableColumn.toString();
            }
//			tableColumn.append("\n--").append("\n-- Inserts of ").append(table).append("\n--\n\n");
//			tableColumn.append("\n/*!40000 ALTER TABLE `").append(table).append("` DISABLE KEYS */;\n");
//			tableColumn.append("\n--\n").append(MysqlUtil.SQL_START_PATTERN);
//			tableColumn.append(" table insert : ").append(table).append("\n--\n");
            tableColumn.append("INSERT INTO \"").append(table).append("\"(");
            ResultSetMetaData metaData = rs.getMetaData();
            int columnCount = metaData.getColumnCount();
            for (int i = 0; i < columnCount; i++) {
                tableColumn.append("\"").append(metaData.getColumnName(i + 1)).append("\", ");
            }
            tableColumn.deleteCharAt(tableColumn.length() - 1).deleteCharAt(tableColumn.length() - 1).append(") VALUES \n");
            rs.beforeFirst();
            StringBuffer tableValue = new StringBuffer();

            int row = 0;
            while (rs.next()) {

                tableValue.append("(");
                for (int i = 0; i < columnCount; i++) {

                    int columnType = metaData.getColumnType(i + 1);
                    int columnIndex = i + 1;

                    if (Objects.isNull(rs.getObject(columnIndex))) {
                        tableValue.append("").append(rs.getObject(columnIndex)).append(", ");
                    } else if (columnType == Types.INTEGER || columnType == Types.TINYINT) {
                        tableValue.append(rs.getLong(columnIndex)).append(", ");
                    } else {
                        String val = rs.getString(columnIndex);
                        val = val.replaceAll("\\n", "");
                        val = val.replaceAll("'", "");
                        tableValue.append("'").append(val).append("', ");
                    }
                }
                tableValue.deleteCharAt(tableValue.length() - 1).deleteCharAt(tableValue.length() - 1);
                if (rs.isLast()) {
                    //tableValue.append(")");
                    StringBuffer sb = new StringBuffer();
                    tableValue.append(");\n");
                    sb.append(tableColumn.toString()).append(tableValue.toString());
                    tableValue.setLength(0);
                    osw.append(sb);
                } else {
                    if (++row % 4000 == 0) {
                        StringBuffer sqlContent = new StringBuffer();
                        tableValue.append(");\n");
                        sqlContent.append(tableColumn.toString()).append(tableValue.toString());
                        logger.info(tableColumn.toString() + tableValue.toString());
                        //tableValue = new StringBuffer();
                        tableValue.setLength(0);
                        osw.append(sqlContent.toString());
                        sqlContent = null;
                    } else {
                        tableValue.append("),\n");
                    }

                }

            }
            //sql.append(";");
            StringBuffer endSql = new StringBuffer();
//			endSql.append("\n--\n").append(MysqlUtil.SQL_END_PATTERN);
//			endSql.append(" table insert : ").append(table).append("\n--\n");
//			// enable FK constraint
//			endSql.append("\n/*!40000 ALTER TABLE `").append(table).append("` ENABLE KEYS */;\n");
            osw.append(endSql);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("GetDataInsertStatement error={},sql={}", e, sqlScript.toString());
        }
        return "";
    }

    /**
     * 生成insert语句
     *
     * @return String generated SQL insert
     * @throws SQLException   exception
     * @throws ParseException
     */
    private Long getDataCountInsertStatement(BackupTableConfig backup, String startTime, String endTime)
            throws SQLException, ParseException {
        Long totalCount = 0L;
        // 1:timeStamp 2：datetime 3:noTime
        String table = backup.getName();
        StringBuilder tableColumn = new StringBuilder();
        StringBuffer sqlScript = new StringBuffer();
        Integer configType = backup.getConfigType();
        if (configType == null) {
            configType = 2;
        }

        sqlScript.append("select count(*) from ").append(table).append(" ");

        if (!StringUtils.isEmpty(startTime) && !StringUtils.isEmpty(endTime)
                && !StringUtils.isEmpty(backup.getTimeFormat())) {
            if (configType == FIGURE_2) {
                if (TIME_STAMP.equalsIgnoreCase(backup.getTimeFormat())) {
                    SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                    Date tempStartTime = sdf.parse(startTime);
                    Date tempEndTime = sdf.parse(endTime);
                    if (STAT_LINK_DAY.equals(table)) {
                        sqlScript.append(" where ").append("day").append(" >= ").append(startTime.substring(0, 10).replace("-", ""));
                        sqlScript.append(" and  ").append("day").append(" <= ").append(endTime.substring(0, 10).replace("-", ""));
                        /*sqlScript.append(" order by  ").append("day").append(" desc");*/
                    } else if (LOG_BROKEN_EVENT.equals(table)
                            || LOG_DEGRADATION_EVENT.equals(table)
                            || "log_lose_de_event".equals(table)) {
                        sqlScript.append(" where ").append("last_active_ts").append(" >= ").append(tempStartTime.getTime() / 1000);
                        sqlScript.append(" and  ").append("start_ts").append(" <= ").append(tempEndTime.getTime() / 1000);
                        /*sqlScript.append(" order by  ").append(backup.getOrderBy()).append(" desc");*/
                    } else {
                        sqlScript.append(" where ").append(backup.getOrderBy()).append(" >= ").append(tempStartTime.getTime() / 1000);
                        sqlScript.append(" and  ").append(backup.getOrderBy()).append(" <= ").append(tempEndTime.getTime() / 1000);
                        /*sqlScript.append(" order by  ").append(backup.getOrderBy()).append(" desc");*/
                    }

                } else if (DATE_TIME.equals(backup.getTimeFormat())) {
                    sqlScript.append(" where ").append(backup.getOrderBy()).append(" >= '").append(startTime);
                    sqlScript.append("' and  ").append(backup.getOrderBy()).append(" <= '").append(endTime).append("'");
                    /*sqlScript.append("' order by  ").append(backup.getOrderBy()).append(" desc");*/
                }
            } /*else {
                sqlScript.append(" order by  ").append(backup.getOrderBy()).append(" desc");
            }*/

        } /*else {
            sqlScript.append(" order by  ").append(backup.getOrderBy()).append(" desc");
        }*/
        StringBuffer sql = new StringBuffer();
        ResultSet rs = null;
        try {
            rs = statement.executeQuery(sqlScript.toString());
            boolean flag = false;
            while (rs.next()) {
                flag = true;
                break;
            }
            if (!flag) {
                return totalCount;
            }
            ResultSetMetaData metaData = rs.getMetaData();
            int columnType = metaData.getColumnType(1);
            int columnIndex = 1;
            if (Objects.isNull(rs.getObject(columnIndex))) {
                totalCount = rs.getLong(String.valueOf(rs.getObject(columnIndex)));
            } else if (columnType == Types.INTEGER || columnType == Types.TINYINT || columnType == Types.BIT) {
                totalCount = rs.getLong(columnIndex);
            } else {
                String val = rs.getString(columnIndex);
                val = val.replace("'", "\\'");
                totalCount = Long.parseLong(val);
            }
        } catch (Exception e) {
            logger.error("getMySqlInsertSql error={},sql={}", e, sqlScript.toString());
            e.printStackTrace();
            throw e;
        } finally {
            if (null != rs) {
                rs.close();
            }
        }
        return totalCount;
    }

    /**
     * 导出clickHouse所有表的结构和数据
     *
     * @param startTime
     * @param endTime
     * @param dateValue
     * @return
     */
    private Result<?> exportClickHouseToSq222(String startTime, String endTime, String dateValue, File sqlFolder, String dateTimeStr) {
        String dirName = backupPath;
        logger.info("save backupPath =: " + dirName);
        //直接写入文件
        if (!sqlFolder.exists()) {
            boolean res = sqlFolder.mkdir();
            if (!res) {
                try {
                    throw new IOException(": Unable to create temp dir: " + sqlFolder.getAbsolutePath());
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
        String clickHouseFileName = getClickHouseFilename(dateTimeStr);// 获得clickhouse文件名
        File file = new File(sqlFolder + SLASH + clickHouseFileName);
        try (FileOutputStream clickHouseOutputStream = new FileOutputStream(file, true);
             OutputStreamWriter osw = new OutputStreamWriter(clickHouseOutputStream, "UTF-8");) {


            StringBuilder sql = new StringBuilder();
//			sql.append("--");
//			sql.append("\n-- Generated by admin");
//			sql.append("\n-- Date: ").append(new SimpleDateFormat("d-M-Y H:m:s").format(new Date()));
//			sql.append("\n--");

            // these declarations are extracted from HeidiSQL
//			sql.append("\n\n/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;");
//			sql.append("\n/*!40101 SET NAMES utf8 */;");
//			sql.append("\n/*!50503 SET NAMES utf8mb4 */;");
//			sql.append("\n/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;");
//			sql.append("\n/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;");
            osw.write(sql.toString());
            compleateNum = 0.00;
            for (String tabName : clickHouseTableNameList) {
                try {
                    if (StringUtils.contains(tabName, ".")) {
                        tabName = StringUtils.split(tabName, ".")[1];
                    }
                    StringBuilder sb = new StringBuilder();
                    sb.append(getClickCreateTableSql(tabName));
                    sb.append(getClickInsertSql(tabName, startTime, endTime));
                    compleateNum++;
                    Double value = compleateNum / tableSize * 100;
                    percentMap.put(dateValue, String.format("%.2f", value));
                    osw.write(sb.toString());
                    sb = new StringBuilder();
                } catch (Exception e) {
                    e.printStackTrace();
                    return new Result<>(MessageEnum.FAIL, "exportClickHouseToSql is error:" + e.getMessage());
                }
            }
            StringBuilder endSql = new StringBuilder();
//			endSql.append("\n/*!40101 SET SQL_MODE=IFNULL(@OLD_SQL_MODE, '') */;");
//			endSql.append(
//					"\n/*!40014 SET FOREIGN_KEY_CHECKS=IF(@OLD_FOREIGN_KEY_CHECKS IS NULL, 1, @OLD_FOREIGN_KEY_CHECKS) */;");
//			endSql.append("\n/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;");
            osw.write(endSql.toString());
            return new Result<>(MessageEnum.SUCCESS, sqlFolder + SLASH + clickHouseFileName);


        } catch (FileNotFoundException e) {
            e.printStackTrace();
        } catch (IOException e) {
            e.printStackTrace();
        }
        return new Result<>(MessageEnum.FAIL, MessageEnum.FAIL.lable());

    }

    private Result<?> exportClickHouseToSql(String startTime, String endTime, String dateValue, File sqlFolder, String dateTimeStr) {
        String dirName = backupPath;
        logger.info("save backupPath =: " + dirName);
        //直接写入文件
        if (!sqlFolder.exists()) {
            boolean res = sqlFolder.mkdir();
            if (!res) {
                try {
                    throw new IOException(": Unable to create temp dir: " + sqlFolder.getAbsolutePath());
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }

        // 获取click所有的视图
        List<Map<String, Object>> allClickView = dataBackupsClickMapper.getAllClickView();

        // 生成ClickHouse视图 SQL 脚本
        String sqlClickViewsScript = generateClickViewsSqlScript(allClickView);
        // 将ClickHouse 视图SQL 脚本写入文件
        writeSqlToFile(sqlFolder + File.separator, "clickhouse_view.sql", sqlClickViewsScript);
        compleateNum = 0.00;
        for (String tabName : clickHouseTableNameList) {
            if (StringUtils.contains(tabName, ".")) {
                tabName = StringUtils.split(tabName, ".")[1];
            }
            try {
                Long tableDataCunt = getTableDataCunt(tabName, startTime, endTime);
                logger.info("表名" + tabName + "数量" + tableDataCunt);
                if (tableDataCunt > 0) {
                    long baseNum = backupDataExportTime.longValue();
                    long multiple = tableDataCunt / baseNum;
                    long remainder = tableDataCunt % baseNum;
                    long startNum = 0;
                    if (multiple > 0) {
                        for (long i = 0; i < multiple; i++) {
                            /*if (handleExportClickHouseData(startTime, endTime, sqlFolder, dateTimeStr, tabName, baseNum, i))
                                return new Result<>(MessageEnum.FAIL, MessageEnum.FAIL.lable());*/
                            handleExportClickHouseDataOne(startTime, endTime, sqlFolder, dateTimeStr, tabName, baseNum, i);
                        }
                    }
                    if (remainder > 0) {
                        /*if (handleExportClickHouseDataTwo(startTime, endTime, sqlFolder, dateTimeStr, tabName, baseNum, multiple, remainder))
                            return new Result<>(MessageEnum.FAIL, MessageEnum.FAIL.lable());*/
                        handleExportClickHouseDataTwo(startTime, endTime, sqlFolder, dateTimeStr, tabName, baseNum, multiple, remainder);
                    }
                } else {
                    /*if (handleExportClickHouseDataThree(sqlFolder, dateTimeStr, tabName))
                        return new Result<>(MessageEnum.FAIL, MessageEnum.FAIL.lable());*/
                    handleExportClickHouseDataThree(sqlFolder, dateTimeStr, tabName);
                }
                compleateNum++;
                Double value = 0.0;
                if (compleateNum >= tableSize) {
                    value = 99.99;
                } else {
                    value = compleateNum / tableSize * 100;
                }
                percentMap.put(dateValue, String.format("%.2f", value));
            } catch (Exception e) {
                e.printStackTrace();
                return new Result<>(MessageEnum.FAIL, "exportClickHouseToSql is error:" + e.getMessage());
            }
        }
        return new Result<>(MessageEnum.SUCCESS, sqlFolder);
    }

    private boolean handleExportClickHouseDataThree(File sqlFolder, String dateTimeStr, String tabName) throws SQLException {
        String clickHouseFileName = getLastNewClickHouseFilename(dateTimeStr, tabName, 0L);// 获得clickhouse文件名
        //生成对应表clickHouse文件
        File file = new File(sqlFolder + SLASH + clickHouseFileName);
        try (FileOutputStream clickHouseOutputStream = new FileOutputStream(file, true); OutputStreamWriter osw = new OutputStreamWriter(clickHouseOutputStream, "UTF-8");) {
            StringBuilder sql = new StringBuilder();
            osw.write(sql.toString());
            /*logger.info("表名"+tabName + "导出数量0");*/
            StringBuilder sbTable = new StringBuilder();
            sbTable.append(getClickCreateTableSql(tabName));
            osw.write(sbTable.toString());
            return true;
        } catch (FileNotFoundException e) {
            /*e.printStackTrace();
            return true;*/
            handleExportClickHouseDataThree(sqlFolder, dateTimeStr, tabName);
        } catch (IOException e) {
            /*e.printStackTrace();
            return true;*/
            handleExportClickHouseDataThree(sqlFolder, dateTimeStr, tabName);
        }
        return false;
    }

    private boolean handleExportClickHouseDataTwo(String startTime, String endTime, File sqlFolder, String dateTimeStr, String tabName, long baseNum, long multiple, long remainder) throws SQLException {
        long startNum;
        String clickHouseFileName = getLastNewClickHouseFilename(dateTimeStr, tabName, multiple);// 获得clickhouse文件名
        //生成对应表clickHouse文件
        File file = new File(sqlFolder + SLASH + clickHouseFileName);
        try (FileOutputStream clickHouseOutputStream = new FileOutputStream(file, true); OutputStreamWriter osw = new OutputStreamWriter(clickHouseOutputStream, "UTF-8");) {
            StringBuilder sql = new StringBuilder();
            osw.write(sql.toString());
            StringBuilder sbTable = new StringBuilder();
            sbTable.append(getClickCreateTableSql(tabName));
            osw.write(sbTable.toString());

            startNum = multiple * baseNum;
            StringBuilder sb = new StringBuilder();
            sb.append(handleClickHouseData(tabName, startTime, endTime, startNum, remainder));
            /*logger.info("表名"+tabName + "数量开始"+startNum+"导出数量"+remainder);*/
            osw.write(sb.toString());
            return true;
        } catch (FileNotFoundException e) {
            /*e.printStackTrace();
            return true;*/
            handleExportClickHouseDataTwo(startTime, endTime, sqlFolder, dateTimeStr, tabName, baseNum, multiple, remainder);
        } catch (IOException e) {
            /*e.printStackTrace();
            return true;*/
            handleExportClickHouseDataTwo(startTime, endTime, sqlFolder, dateTimeStr, tabName, baseNum, multiple, remainder);
        }
        return false;
    }

    private boolean handleExportClickHouseDataOne(String startTime, String endTime, File sqlFolder, String dateTimeStr, String tabName, long baseNum, long i) throws SQLException {
        long startNum;
        String clickHouseFileName = getLastNewClickHouseFilename(dateTimeStr, tabName, i);// 获得clickhouse文件名
        //生成对应表clickHouse文件
        File file = new File(sqlFolder + SLASH + clickHouseFileName);
        try (FileOutputStream clickHouseOutputStream = new FileOutputStream(file, true); OutputStreamWriter osw = new OutputStreamWriter(clickHouseOutputStream, "UTF-8");) {
            StringBuilder sql = new StringBuilder();
            osw.write(sql.toString());
            StringBuilder sbTable = new StringBuilder();
            sbTable.append(getClickCreateTableSql(tabName));
            osw.write(sbTable.toString());

            StringBuilder sb = new StringBuilder();
            startNum = (i) * baseNum;
            sb.append(handleClickHouseData(tabName, startTime, endTime, startNum, baseNum));
            /*logger.info("表名"+tabName + "数量开始"+startNum+"导出数量"+baseNum);*/
            osw.write(sb.toString());
            return true;
        } catch (FileNotFoundException e) {
            /*e.printStackTrace();*/
            handleExportClickHouseDataOne(startTime, endTime, sqlFolder, dateTimeStr, tabName, baseNum, i);
            /*return true;*/
        } catch (IOException e) {
            handleExportClickHouseDataOne(startTime, endTime, sqlFolder, dateTimeStr, tabName, baseNum, i);
            /*e.printStackTrace();
            return true;*/
        }
        return false;
    }

    private String handleClickHouseData(String tableName, String startTime, String endTime, Long startNum, Long limitNum) throws SQLException {
        StringBuilder sql = new StringBuilder();
        StringBuilder sqlScript = new StringBuilder();
        if (LINK_EVENT_DATA_SUBLIST.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select * from ").append(tableName);
            sqlScript.append(" where ").append("toDateTime(report_end_ts)").append(" >= ")
                    .append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_end_ts)").append(" <= ").append("'" + endTime + "'");
            sqlScript.append(" order by  ").append("report_end_ts").append(" desc limit " + startNum + "," + limitNum + " ");
        } else if (LINK_RUN_TIME.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select * from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_ts)").append(" <= ").append("'" + endTime + "'");
            sqlScript.append(" order by  ").append("report_ts").append(" desc limit " + startNum + "," + limitNum + " ");
        } else if (LINK_EVENT_DATA.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select * from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_end_ts)").append(" >= ")
                    .append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_end_ts)").append(" <= ").append("'" + endTime + "'");
            sqlScript.append(" order by  ").append("report_end_ts").append(" desc limit " + startNum + "," + limitNum + " ");
        } else if (NODE_EVENT_DATA.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select * from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_end_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_end_ts)").append(" <= ").append("'" + endTime + "'");
            sqlScript.append(" order by  ").append("report_end_ts").append(" desc limit  " + startNum + "," + limitNum + " ");
        } else if (NODE_EVENT_DATA_COUNT.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select * from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_end_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_end_ts)").append(" <= ").append("'" + endTime + "'");
            sqlScript.append(" order by  ").append("report_end_ts").append(" desc limit  " + startNum + "," + limitNum + " ");
        } else if (TASK_RUN_TIME.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select * from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_ts)").append(" <= ").append("'" + endTime + "'");
            sqlScript.append(" order by  ").append("report_ts").append(" desc limit  " + startNum + "," + limitNum + " ");
        } else if (LINK_RUN_TIME_DATA.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select * from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_ts)").append(" <= ").append("'" + endTime + "'");
            sqlScript.append(" order by  ").append("report_ts").append(" desc limit  " + startNum + "," + limitNum + " ");
        }else if (FLOW_INTERFACE_SPEED_AND_RATE.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select * from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_ts)").append(" <= ").append("'" + endTime + "'");
            sqlScript.append(" order by  ").append("report_ts").append(" desc limit  " + startNum + "," + limitNum + " ");
        }else if (SFLOW_DATA_APPLY_DAY.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select * from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_ts)").append(" <= ").append("'" + endTime + "'");
            sqlScript.append(" order by  ").append("report_ts").append(" desc limit  " + startNum + "," + limitNum + " ");
        }else if (SFLOW_DATA_APPLY_HOUR.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select * from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_ts)").append(" <= ").append("'" + endTime + "'");
            sqlScript.append(" order by  ").append("report_ts").append(" desc limit  " + startNum + "," + limitNum + " ");
        }else if (SFLOW_DATA_IP_DAY.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select * from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_ts)").append(" <= ").append("'" + endTime + "'");
            sqlScript.append(" order by  ").append("report_ts").append(" desc limit  " + startNum + "," + limitNum + " ");
        }else if (SFLOW_DATA_IP_HOUR.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select * from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_ts)").append(" <= ").append("'" + endTime + "'");
            sqlScript.append(" order by  ").append("report_ts").append(" desc limit  " + startNum + "," + limitNum + " ");
        }else if (tableName.contains(SFLOW_DATA_) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select * from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_ts)").append(" <= ").append("'" + endTime + "'");
            sqlScript.append(" order by  ").append("report_ts").append(" desc limit  " + startNum + "," + limitNum + " ");
        } else if (!StringUtils.isEmpty(startTime) && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select * from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(create_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(create_ts)").append(" <= ").append("'" + endTime + "'");
            sqlScript.append(" order by  ").append("create_ts").append(" desc limit " + startNum + "," + limitNum + " ");
        } else {
            sqlScript.append("select * from ").append(tableName).append(" ");
            sqlScript.append(" order by  ").append("create_ts").append(" desc limit " + startNum + "," + limitNum + " ");
        }
        StringBuffer tableColumn = new StringBuffer();
        StringBuffer tableValue = new StringBuffer();
        ClickHouseResultSet rs = null;
        try {

            rs = (ClickHouseResultSet) clickStatement.executeQuery(sqlScript.toString());
            boolean flag = false;
            while (rs.next()) {
                flag = true;
                break;
            }
            if (!flag) {
                return tableColumn.toString();
            }
//			tableColumn.append("\n--").append("\n-- Inserts of ").append(tableName).append("\n--\n\n");
//			tableColumn.append("\n/*!40000 ALTER TABLE `").append(tableName).append("` DISABLE KEYS */;\n");
//			tableColumn.append("\n--\n").append(MysqlUtil.SQL_START_PATTERN);
//			tableColumn.append(" table insert : ").append(tableName).append("\n--\n");
            tableColumn.append("INSERT INTO `").append(tableName).append("`(");
            ResultSetMetaData metaData = rs.getMetaData();
            int columnCount = metaData.getColumnCount();
            for (int i = 0; i < columnCount; i++) {
                tableColumn.append("`").append(metaData.getColumnName(i + 1)).append("`, ");
            }
            tableColumn.deleteCharAt(tableColumn.length() - 1).deleteCharAt(tableColumn.length() - 1).append(") VALUES \n");
            // rs.beforeFirst();
            int row = 0;
            while (rs.next()) {
                tableValue.append("(");
                for (int i = 0; i < columnCount; i++) {

                    int columnType = metaData.getColumnType(i + 1);
                    int columnIndex = i + 1;

                    if (Objects.isNull(rs.getObject(columnIndex))) {
                        tableValue.append("").append(rs.getObject(columnIndex)).append(", ");
                    } else if (columnType == Types.INTEGER || columnType == Types.TINYINT || columnType == Types.BIT) {
                        tableValue.append(rs.getLong(columnIndex)).append(", ");
                    } else {
                        String val = rs.getString(columnIndex);
                        val = val.replace("'", "\\'");
                        tableValue.append("'").append(val).append("', ");
                    }
                }
                tableValue.deleteCharAt(tableValue.length() - 1).deleteCharAt(tableValue.length() - 1);
                if (rs.isLast()) {
                    //tableValue.append(")");
                    tableValue.append(")\n;");
                    sql.append(tableColumn.toString()).append(tableValue.toString());
                    /*logger.info(tableColumn.toString() + tableValue.toString());*/
                    tableValue.setLength(0);
                } else {
                    if (++row % 4000 == 0) {
                        tableValue.append(")\n;");
                        sql.append(tableColumn.toString()).append(tableValue.toString());
                        /*logger.info(tableColumn.toString() + tableValue.toString());*/
                        tableValue.setLength(0);
                        //= new StringBuffer();
                    } else {
                        tableValue.append("),");
                    }
                }
            }

            //	sql.append(";");
//			sql.append("\n--\n").append(MysqlUtil.SQL_END_PATTERN);
//			sql.append(" table insert : ").append(tableName).append("\n--\n");
//			sql.append("\n/*!40000 ALTER TABLE `").append(tableName).append("` ENABLE KEYS */;\n");
        } catch (Exception e) {
            logger.error("getClickInsertSql error={},sql={}", e, sqlScript.toString());
            e.printStackTrace();
        } finally {
            rs.close();
        }
        return sql.toString();
    }

    /**
     * 计算每张表总数量
     *
     * @return
     */
    public Long getTableDataCunt(String tableName, String startTime, String endTime)
            throws SQLException, ParseException {
        StringBuilder sql = new StringBuilder();
        Long totalCount = 0L;
        StringBuffer sqlScript = new StringBuffer();
        if (LINK_EVENT_DATA_SUBLIST.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select count(*) as count from ").append(tableName);
            sqlScript.append(" where ").append("toDateTime(report_end_ts)").append(" >= ")
                    .append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_end_ts)").append(" <= ").append("'" + endTime + "'");
        } else if (LINK_RUN_TIME.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select count(*) as count from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_ts)").append(" <= ").append("'" + endTime + "'");
        } else if (LINK_EVENT_DATA.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select count(*) as count from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_end_ts)").append(" >= ")
                    .append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_end_ts)").append(" <= ").append("'" + endTime + "'");
        } else if (NODE_EVENT_DATA.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select count(*) as count from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_end_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_end_ts)").append(" <= ").append("'" + endTime + "'");
        } else if (NODE_EVENT_DATA_COUNT.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select count(*) as count from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_end_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_end_ts)").append(" <= ").append("'" + endTime + "'");
        } else if (TASK_RUN_TIME.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select count(*) as count from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_ts)").append(" <= ").append("'" + endTime + "'");
        } else if (LINK_RUN_TIME_DATA.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select count(*) as count from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_ts)").append(" <= ").append("'" + endTime + "'");
        }else if (FLOW_INTERFACE_SPEED_AND_RATE.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select count(*) as count from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_ts)").append(" <= ").append("'" + endTime + "'");
        }else if (SFLOW_DATA_APPLY_DAY.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select count(*) as count from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_ts)").append(" <= ").append("'" + endTime + "'");
        }else if (SFLOW_DATA_APPLY_HOUR.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select count(*) as count from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_ts)").append(" <= ").append("'" + endTime + "'");
        }else if (SFLOW_DATA_IP_DAY.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select count(*) as count from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_ts)").append(" <= ").append("'" + endTime + "'");
        }else if (SFLOW_DATA_IP_HOUR.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select count(*) as count from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_ts)").append(" <= ").append("'" + endTime + "'");
        }else if (tableName.contains(SFLOW_DATA_) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select count(*) as count from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_ts)").append(" <= ").append("'" + endTime + "'");
        } else if (!StringUtils.isEmpty(startTime) && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select count(*) as count from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(create_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(create_ts)").append(" <= ").append("'" + endTime + "'");
        } else {
            sqlScript.append("select count(*) as count from ").append(tableName).append(" ");
        }
        StringBuffer tableColumn = new StringBuffer();
        StringBuffer tableValue = new StringBuffer();
        ClickHouseResultSet rs = null;
        try {
            rs = (ClickHouseResultSet) clickStatement.executeQuery(sqlScript.toString());
            boolean flag = false;
            while (rs.next()) {
                flag = true;
                break;
            }
            if (!flag) {
                return totalCount;
            }
            ResultSetMetaData metaData = rs.getMetaData();
            int columnType = metaData.getColumnType(1);
            int columnIndex = 1;
            if (Objects.isNull(rs.getObject(columnIndex))) {
                totalCount = rs.getLong(String.valueOf(rs.getObject(columnIndex)));
            } else if (columnType == Types.INTEGER || columnType == Types.TINYINT || columnType == Types.BIT) {
                totalCount = rs.getLong(columnIndex);
            } else {
                String val = rs.getString(columnIndex);
                val = val.replace("'", "\\'");
                totalCount = Long.parseLong(val);
            }
        } catch (Exception e) {
            logger.error("getClickInsertSql error={},sql={}", e, sqlScript.toString());
            e.printStackTrace();
        } finally {
            if (null != rs) {
                rs.close();
            }
        }
        return totalCount;
    }

    private Object getClickCreateTableSql(String tabName) throws SQLException {
        StringBuilder sql = new StringBuilder();
        ResultSet rs = null;
        boolean addIfNotExists = true;
        if (tabName != null && !tabName.isEmpty()) {
            rs = clickStatement.executeQuery("SHOW CREATE TABLE " + tabName);
            while (rs.next()) {
                String query = rs.getString(1);
                if (addIfNotExists) {
                    query = query.trim().replace("CREATE TABLE", "CREATE TABLE IF NOT EXISTS");
                }
                String s = StringUtils.substring(query, StringUtils.lastIndexOf(query, "EXISTS") + "EXISTS".length(), StringUtils.indexOf(query, "("));
                String createTableSql = StringUtils.replace(query, s, " " + tabName);

//				sql.append("\n\n--");
//				sql.append("\n").append(MysqlUtil.SQL_START_PATTERN).append("  table dump : " + tabName);
//				sql.append("\n--\n\n");
                sql.append(createTableSql).append(";\n\n");
            }
//			sql.append("\n--");
//			sql.append("\n").append(MysqlUtil.SQL_END_PATTERN).append("  table dump : ").append(tabName);
//			sql.append("\n--\n\n");
        }
        if (rs != null) {
            rs.close();
        }
        return sql.toString();
    }

    /**
     * 生成clickHouse的insert语句
     *
     * @param tableName
     * @param startTime
     * @param endTime
     * @return
     * @throws SQLException
     * @throws ParseException
     */
    private String getClickInsertSql(String tableName, String startTime, String endTime)
            throws SQLException, ParseException {
        StringBuilder sql = new StringBuilder();
        StringBuffer sqlScript = new StringBuffer();

        int limit = 100000;
        if (LINK_EVENT_DATA_SUBLIST.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select * from ").append(tableName);
//					.append(" leds LEFT JOIN link_event_data AS led ON leds.event_data_id = led.id");
            sqlScript.append(" where ").append("toDateTime(report_end_ts)").append(" >= ")
                    .append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_end_ts)").append(" <= ").append("'" + endTime + "'");
            sqlScript.append(" order by  ").append("report_end_ts").append(" desc limit " + limit);
        } else if (LINK_RUN_TIME.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select * from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_ts)").append(" <= ").append("'" + endTime + "'");
            sqlScript.append(" order by  ").append("report_ts").append(" desc limit  " + limit);
        } else if (LINK_EVENT_DATA.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select * from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_end_ts)").append(" >= ")
                    .append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_end_ts)").append(" <= ").append("'" + endTime + "'");
            sqlScript.append(" order by  ").append("report_end_ts").append(" desc limit  " + limit);
        } else if (NODE_EVENT_DATA.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select * from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_end_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_end_ts)").append(" <= ").append("'" + endTime + "'");
            sqlScript.append(" order by  ").append("report_end_ts").append(" desc limit  " + limit);
        } else if (NODE_EVENT_DATA_COUNT.equals(tableName) && !StringUtils.isEmpty(startTime)
                && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select * from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(report_end_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(report_end_ts)").append(" <= ").append("'" + endTime + "'");
            sqlScript.append(" order by  ").append("report_end_ts").append(" desc limit  " + limit);
        } else if (!StringUtils.isEmpty(startTime) && !StringUtils.isEmpty(endTime)) {
            sqlScript.append("select * from ").append(tableName).append(" ");
            sqlScript.append(" where ").append("toDateTime(create_ts)").append(" >= ").append("'" + startTime + "'");
            sqlScript.append(" and  ").append("toDateTime(create_ts)").append(" <= ").append("'" + endTime + "'");
            sqlScript.append(" order by  ").append("create_ts").append(" desc limit  " + limit);
        } else {
            sqlScript.append("select * from ").append(tableName).append(" ");
            sqlScript.append(" order by  ").append("create_ts").append(" desc limit  " + limit);
        }
        StringBuffer tableColumn = new StringBuffer();
        StringBuffer tableValue = new StringBuffer();
        ClickHouseResultSet rs = null;
        try {

            rs = (ClickHouseResultSet) clickStatement.executeQuery(sqlScript.toString());
            boolean flag = false;
            while (rs.next()) {
                flag = true;
                break;
            }
            if (!flag) {
                return tableColumn.toString();
            }
//			tableColumn.append("\n--").append("\n-- Inserts of ").append(tableName).append("\n--\n\n");
//			tableColumn.append("\n/*!40000 ALTER TABLE `").append(tableName).append("` DISABLE KEYS */;\n");
//			tableColumn.append("\n--\n").append(MysqlUtil.SQL_START_PATTERN);
//			tableColumn.append(" table insert : ").append(tableName).append("\n--\n");
            tableColumn.append("INSERT INTO `").append(tableName).append("`(");
            ResultSetMetaData metaData = rs.getMetaData();
            int columnCount = metaData.getColumnCount();
            for (int i = 0; i < columnCount; i++) {
                tableColumn.append("`").append(metaData.getColumnName(i + 1)).append("`, ");
            }
            tableColumn.deleteCharAt(tableColumn.length() - 1).deleteCharAt(tableColumn.length() - 1).append(") VALUES \n");
            // rs.beforeFirst();
            int row = 0;
            while (rs.next()) {
                tableValue.append("(");
                for (int i = 0; i < columnCount; i++) {

                    int columnType = metaData.getColumnType(i + 1);
                    int columnIndex = i + 1;

                    if (Objects.isNull(rs.getObject(columnIndex))) {
                        tableValue.append("").append(rs.getObject(columnIndex)).append(", ");
                    } else if (columnType == Types.INTEGER || columnType == Types.TINYINT || columnType == Types.BIT) {
                        tableValue.append(rs.getLong(columnIndex)).append(", ");
                    } else {
                        String val = rs.getString(columnIndex);
                        val = val.replace("'", "\\'");
                        tableValue.append("'").append(val).append("', ");
                    }
                }
                tableValue.deleteCharAt(tableValue.length() - 1).deleteCharAt(tableValue.length() - 1);
                if (rs.isLast()) {
                    //tableValue.append(")");
                    tableValue.append(")\n;");
                    sql.append(tableColumn.toString()).append(tableValue.toString());
                    logger.info(tableColumn.toString() + tableValue.toString());
                    tableValue.setLength(0);
                } else {
                    if (++row % 4000 == 0) {
                        tableValue.append(")\n;");
                        sql.append(tableColumn.toString()).append(tableValue.toString());
                        logger.info(tableColumn.toString() + tableValue.toString());
                        tableValue.setLength(0);
                        //= new StringBuffer();
                    } else {
                        tableValue.append("),");
                    }
                }
            }

            //	sql.append(";");
//			sql.append("\n--\n").append(MysqlUtil.SQL_END_PATTERN);
//			sql.append(" table insert : ").append(tableName).append("\n--\n");
//			sql.append("\n/*!40000 ALTER TABLE `").append(tableName).append("` ENABLE KEYS */;\n");
        } catch (Exception e) {
            logger.error("getClickInsertSql error={},sql={}", e, sqlScript.toString());
            e.printStackTrace();
        } finally {
            rs.close();
        }
        String finalSql = sql.toString();
        return finalSql;
    }

    /**
     * 获取map中的缓存值
     */
    @Override
    public String getPercent(String dateValue) {
        if (percentMap.containsKey(dateValue)) {
            return percentMap.get(dateValue);
        }
        return "0";
    }

    /**
     * 生成create语句
     *
     * @param table the table concerned
     * @return String
     * @throws SQLException exception
     */
    private String getTableInsertStatement(String table, OutputStreamWriter osw, boolean addSeq) throws SQLException {
        StringBuilder sql = new StringBuilder();
        ResultSet rs = null;
        boolean addIfNotExists = true;
        String seqSqlTemplate = "\t\tCREATE SEQUENCE \"anpm\".\"{seqName}\"\n" +
                "\t\tINCREMENT 1\n" +
                "\t\tMINVALUE  1\n" +
                "\t\tMAXVALUE 9223372036854775807\n" +
                "\t\tSTART {startValue}\n" +
                "\t\tCACHE 1;";
        if (table != null && !table.isEmpty()) {
            /*rs = statement.executeQuery("SHOW CREATE TABLE " + "`" + table + "`;");*/
            rs = statement.executeQuery("SELECT PG_CATALOG.PG_GET_TABLEDEF(" + "'" + table + "');");
            while (rs.next()) {
                /*String qtbl = rs.getString(1);*/
                String query = rs.getString(1);
//				sql.append("\n\n--");
//				sql.append("\n").append(MysqlUtil.SQL_START_PATTERN).append("  table dump : ").append(qtbl);
//				sql.append("\n--\n\n");
                if (addIfNotExists) {
                    query = query.trim().replace("CREATE TABLE", "CREATE TABLE IF NOT EXISTS");
                }
                sql.append(query).append(";\n\n");
            }
            String seqName = getSeqNameForTableSql(sql.toString());
            if (seqName != null && addSeq) {
                String lastValue = "";
                rs = statement.executeQuery("SELECT \"last_value\" FROM " + seqName + " ;");
                while (rs.next()) {
                    lastValue = rs.getString(1);
                }
                //
                String seqSql = seqSqlTemplate.replace("{seqName}", seqName).replace("{startValue}", lastValue);
                try {
                    osw.append(seqSql);
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }

//			sql.append("\n\n--");
//			sql.append("\n").append(MysqlUtil.SQL_END_PATTERN).append("  table dump : ").append(table);
//			sql.append("\n--\n\n");
        }
        try {
            osw.append(sql.toString());
        } catch (IOException e) {
            e.printStackTrace();
        }
        return "";
    }

    private String getSeqNameForTableSql(String sql) {
        for (String line : sql.split(SPLIT)
        ) {
            try {
                if (line.contains("DEFAULT nextval")) {
                    return line.split("DEFAULT nextval")[1].split("'")[1];
                }
            } catch (Exception e) {
                return null;
            }
        }
        return null;
    }

    /**
     * 生成insert语句
     *
     * @return String generated SQL insert
     * @throws SQLException   exception
     * @throws ParseException
     */
    private String getDataInsertStatement(BackupTableConfig backup, String startTime, String endTime, OutputStreamWriter osw)
            throws SQLException, ParseException {

        // 1:timeStamp 2：datetime 3:noTime
        String table = backup.getName();
        StringBuilder tableColumn = new StringBuilder();
        StringBuffer sqlScript = new StringBuffer();
        Integer configType = backup.getConfigType();
        if (configType == null) {
            configType = 2;
        }

        sqlScript.append("select * from ").append(table).append(" ");

        if (!StringUtils.isEmpty(startTime) && !StringUtils.isEmpty(endTime)
                && !StringUtils.isEmpty(backup.getTimeFormat())) {
            if (configType == FIGURE_2) {
                if (TIME_STAMP.equalsIgnoreCase(backup.getTimeFormat())) {
                    SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                    Date tempStartTime = sdf.parse(startTime);
                    Date tempEndTime = sdf.parse(endTime);
                    if (STAT_LINK_DAY.equals(table)) {
                        sqlScript.append(" where ").append("day").append(" >= ").append(startTime.substring(0, 10).replace("-", ""));
                        sqlScript.append(" and  ").append("day").append(" <= ").append(endTime.substring(0, 10).replace("-", ""));
                        sqlScript.append(" order by  ").append("day").append(" desc limit 100000");
                    } else if (LOG_BROKEN_EVENT.equals(table)
                            || LOG_DEGRADATION_EVENT.equals(table)
                            || LOG_LOSE_DE_EVENT.equals(table)) {
                        sqlScript.append(" where ").append("last_active_ts").append(" >= ").append(tempStartTime.getTime() / 1000);
                        sqlScript.append(" and  ").append("start_ts").append(" <= ").append(tempEndTime.getTime() / 1000);
                        sqlScript.append(" order by  ").append(backup.getOrderBy()).append(" desc limit 100000");
                    } else {
                        sqlScript.append(" where ").append(backup.getOrderBy()).append(" >= ").append(tempStartTime.getTime() / 1000);
                        sqlScript.append(" and  ").append(backup.getOrderBy()).append(" <= ").append(tempEndTime.getTime() / 1000);
                        sqlScript.append(" order by  ").append(backup.getOrderBy()).append(" desc limit 100000");
                    }

                } else if (DATE_TIME.equals(backup.getTimeFormat())) {
                    sqlScript.append(" where ").append(backup.getOrderBy()).append(" >= '").append(startTime);
                    sqlScript.append("' and  ").append(backup.getOrderBy()).append(" <= '").append(endTime);
                    sqlScript.append("' order by  ").append(backup.getOrderBy()).append(" desc limit 100000");
                }
            } else {
                sqlScript.append(" order by  ").append(backup.getOrderBy()).append(" desc limit 100000");
            }

        } else {
            sqlScript.append(" order by  ").append(backup.getOrderBy()).append(" desc limit 100000");
        }
        StringBuffer sql = new StringBuffer();
        try {

            ResultSet rs = statement.executeQuery(sqlScript.toString());
            rs.last();
            long rowCount = rs.getRow();
            if (rowCount <= 0) {
                return tableColumn.toString();
            }
//			tableColumn.append("\n--").append("\n-- Inserts of ").append(table).append("\n--\n\n");
//			tableColumn.append("\n/*!40000 ALTER TABLE `").append(table).append("` DISABLE KEYS */;\n");
//			tableColumn.append("\n--\n").append(MysqlUtil.SQL_START_PATTERN);
//			tableColumn.append(" table insert : ").append(table).append("\n--\n");
            tableColumn.append("INSERT INTO `").append(table).append("`(");
            ResultSetMetaData metaData = rs.getMetaData();
            int columnCount = metaData.getColumnCount();
            for (int i = 0; i < columnCount; i++) {
                tableColumn.append("`").append(metaData.getColumnName(i + 1)).append("`, ");
            }
            tableColumn.deleteCharAt(tableColumn.length() - 1).deleteCharAt(tableColumn.length() - 1).append(") VALUES \n");
            rs.beforeFirst();
            StringBuffer tableValue = new StringBuffer();

            int row = 0;
            while (rs.next()) {

                tableValue.append("(");
                for (int i = 0; i < columnCount; i++) {

                    int columnType = metaData.getColumnType(i + 1);
                    int columnIndex = i + 1;

                    if (Objects.isNull(rs.getObject(columnIndex))) {
                        tableValue.append("").append(rs.getObject(columnIndex)).append(", ");
                    } else if (columnType == Types.INTEGER || columnType == Types.TINYINT || columnType == Types.BIT) {
                        tableValue.append(rs.getLong(columnIndex)).append(", ");
                    } else {
                        String val = rs.getString(columnIndex);
                        val = val.replace("'", "\\'");
                        tableValue.append("'").append(val).append("', ");
                    }
                }
                tableValue.deleteCharAt(tableValue.length() - 1).deleteCharAt(tableValue.length() - 1);
                if (rs.isLast()) {
                    //tableValue.append(")");
                    StringBuffer sb = new StringBuffer();
                    tableValue.append(");\n");
                    sb.append(tableColumn.toString()).append(tableValue.toString());
                    tableValue.setLength(0);
                    osw.append(sb);
                } else {
                    if (++row % 4000 == 0) {
                        StringBuffer sqlContent = new StringBuffer();
                        tableValue.append(");\n");
                        sqlContent.append(tableColumn.toString()).append(tableValue.toString());
                        logger.info(tableColumn.toString() + tableValue.toString());
                        //tableValue = new StringBuffer();
                        tableValue.setLength(0);
                        osw.append(sqlContent.toString());
                        sqlContent = null;
                    } else {
                        tableValue.append("),\n");
                    }

                }

            }
            //sql.append(";");
            StringBuffer endSql = new StringBuffer();
//			endSql.append("\n--\n").append(MysqlUtil.SQL_END_PATTERN);
//			endSql.append(" table insert : ").append(table).append("\n--\n");
//			// enable FK constraint
//			endSql.append("\n/*!40000 ALTER TABLE `").append(table).append("` ENABLE KEYS */;\n");
            osw.append(endSql);
        } catch (Exception e) {
            logger.error("GetDataInsertStatement error={},sql={}", e, sqlScript.toString());
        }
        return "";
    }

    /**
     * 清理临时文件
     *
     * @param preserveZipFile bool
     */
    public void clearTempFiles(boolean preserveZipFile) {

        String dirName = backupPath;

        // delete the temp sql file
        File sqlFile = new File(dirName + "/sql/" + mysqlFileName);
        if (sqlFile.exists()) {
            boolean res = sqlFile.delete();
            logger.info(": " + sqlFile.getAbsolutePath() + " deleted successfully? " + (res ? " TRUE " : " FALSE "));
        } else {
            logger.info(": " + sqlFile.getAbsolutePath() + " DOES NOT EXIST while clearing Temp Files");
        }

        File sqlFolder = new File(dirName + "/sql");
        if (sqlFolder.exists()) {
            boolean res = sqlFolder.delete();
            logger.info(": " + sqlFolder.getAbsolutePath() + " deleted successfully? " + (res ? " TRUE " : " FALSE "));
        } else {
            logger.info(": " + sqlFolder.getAbsolutePath() + " DOES NOT EXIST while clearing Temp Files");
        }

        if (!preserveZipFile) {

            // delete the zipFile
            File zipFile = new File(zipFileName);
            if (zipFile.exists()) {
                boolean res = zipFile.delete();
                logger.info(
                        ": " + zipFile.getAbsolutePath() + " deleted successfully? " + (res ? " TRUE " : " FALSE "));
            } else {
                logger.info(": " + zipFile.getAbsolutePath() + " DOES NOT EXIST while clearing Temp Files");
            }

            // delete the temp folder
            File folder = new File(dirName);
            if (folder.exists()) {
                boolean res = folder.delete();
                logger.info(": " + folder.getAbsolutePath() + " deleted successfully? " + (res ? " TRUE " : " FALSE "));

            } else {
                logger.info(": " + folder.getAbsolutePath() + " DOES NOT EXIST while clearing Temp Files");
            }
        }

        logger.info("generated temp files cleared successfully");
    }

    /**
     * 生成文件名 sql file name.
     *
     * @return String
     */
    public String getMySqlFilename(String dateTimeStr) {
        return dateTimeStr + "_" + mysqlDatabase + "_database_mysql.sql";
    }

    public String getNewMySqlFilename(String dateTimeStr, String tableName, Long index) {
        return dateTimeStr + "_" + mysqlDatabase + "_" + tableName + "_" + index + "_database_opengauss.sql";
    }

    public String getClickHouseFilename(String dateTimeStr) {
        DBConfigPo dbConfig = getClickHouseConfig();
        return dateTimeStr + "_" + dbConfig.getDataBase() + "_database_click.sql";
    }

    public String getLastNewClickHouseFilename(String dateTimeStr, String tableName, Long index) {
        DBConfigPo dbConfig = getClickHouseConfig();
        return dateTimeStr + "_" + dbConfig.getDataBase() + "_" + tableName + "_" + index + "_database_click.sql";
    }

    /**
     * 获取备份的sql zip文件
     *
     * @return
     */
    public File getGeneratedZipFile() {
        if (generatedZipFile != null && generatedZipFile.exists()) {
            return generatedZipFile;
        }
        return null;
    }

    /**
     * 生成openGauss视图sql脚本
     *
     * @return
     */
    public String generateViewsSqlScript(List<Map<String, Object>> views) {
        StringBuilder sqlScript = new StringBuilder();

        for (Map<String, Object> view : views) {
            String viewName = (String) view.get("name");
            String definition = (String) view.get("ddl");

            // 生成 CREATE VIEW 语句
            String createViewSql = String.format("CREATE OR REPLACE VIEW %s AS %s;\n", viewName, definition);
            sqlScript.append(createViewSql);
        }

        return sqlScript.toString();
    }

    /**
     * 生成ClickHouse视图sql脚本
     *
     * @return
     */
    public String generateClickViewsSqlScript(List<Map<String, Object>> views) {
        StringBuilder sqlScript = new StringBuilder();

        for (Map<String, Object> view : views) {
            String definition = (String) view.get("ddl");
            // 生成 CREATE VIEW 语句
            sqlScript.append(definition);
        }

        return sqlScript.toString();
    }

    /**
     * 生成openGauss函数的sql脚本
     *
     * @return
     */
    public String generateFuncsSqlScript(List<Map<String, Object>> funcs) {
        StringBuilder sqlScript = new StringBuilder();

        for (Map<String, Object> func : funcs) {
            String definition = (String) func.get("processedContent");

            // 生成 CREATE FUNCTION 语句
            sqlScript.append(definition);
        }

        return sqlScript.toString();
    }

    /**
     * 处理查询返回的ddl语句
     *
     * @return
     */
    public String extractFunctionContent(String ddlSql) {
        // 使用正则表达式提取 CREATE 开头至 $function$; 结尾的内容
        String patternString = "(?s)CREATE.*?\\$function\\$;";
        Pattern pattern = Pattern.compile(patternString);
        Matcher matcher = pattern.matcher(ddlSql);

        if (matcher.find()) {
            // 获取提取的内容并替换连续的双引号
            String extractedContent = matcher.group().replaceAll("\"\"", "\"");
            return extractedContent;
        } else {
            // 未匹配，返回空
            return "";
        }
    }

    public void writeSqlToFile(String folderPath, String fileName, String sqlScript) {
        try {
            // 创建文件夹
            File folder = new File(folderPath);
            if (!folder.exists()) {
                folder.mkdirs();
            }

            // 创建文件
            File file = new File(folder, fileName);

            try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
                // 将 SQL 脚本写入文件
                writer.write(sqlScript);
                System.out.println("SQL script has been written to " + file.getAbsolutePath());
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

}
