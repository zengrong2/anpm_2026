package com.wdkj.plugs.backup.web;

import ch.ethz.ssh2.Connection;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.jcraft.jsch.ChannelSftp;
import com.jcraft.jsch.Session;
import com.wdkj.plugs.backup.service.IDataBackupJdbcService;
import com.wdkj.plugs.backup.service.IDataBackupsService;
import com.wdkj.plugs.backup.util.BackShellUtil;
import com.wdkj.plugs.backup.util.DataBackupUtil;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ISecretKeyService;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.groups.DefaultGroups;
import com.wdkj.plugs.groups.ValidationOrder;
import com.wdkj.plugs.model.po.DatabaseBackup;
import com.wdkj.plugs.utils.aes.AESUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.ip.IPPoolUtil;
import com.wdkj.plugs.utils.shell.ShellUtil;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.sshd.client.SshClient;
import org.apache.sshd.client.session.ClientSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * 数据备份
 */
@RestController
@RequestMapping("/backupData")

@CrossOrigin
public class BackupDataController extends MController {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(BackupDataController.class);

    //    @Value("${spring.datasource.mysql.jdbcUrl}")
//    public String URL = null;
//    @Value("${spring.datasource.mysql.username}")
//    public String USERNAME = null;
//    @Value("${spring.datasource.mysql.password}")
//    public String PASSWORD = null;
    @Value("${anpm.backup-path:/web/backup-path}")
    public String backupPath = "";

    @Value("${anpm.monitor-timeout:3600000}")
    private int timeout;

    @Autowired
    private IDataBackupsService dataBackupsService;

    @Autowired
    private IDataBackupJdbcService dataBackupJdbcService;
    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;
    @Autowired
    private ISecretKeyService secretKeyService;

    /**
     * 数据备份
     *
     * @return
     */
    @PostMapping("/backup")
      public Result<?> backup(String startTime, String endTime, String dateValue,
                            String serverIp, String serverUserName,
                            String serverPassword, String serverDestDir,
                            Integer type, Integer requestCount,
                            HttpServletRequest request) {


        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        ClientSession conn = null;
        SshClient client = null;
        final Result<?>[] result = {new Result<>(MessageEnum.SUCCESS)};
        try {
            //数据校验
            if (type != null) {

                switch (type) {
                    case 0:
                        //本地备份
                        Result<?> result1 = valitedDate(startTime, endTime, dateValue);
                        if (result1 != null) {
                            return result1;
                        }
                        break;
                    case 1:
                        //远程备份
                        Result<?> result2 = valitedDate(startTime, endTime, dateValue);
                        if (result2 != null) {
                            return result2;
                        }
                        //校验远程备份相关数据
                        Result<?> result3 = valitedOther(serverUserName, serverPassword, serverDestDir, serverIp);
                        if (result3 != null) {
                            return result3;
                        }
                        //解密
                        serverUserName = secretKeyService.getRealValueByWeb(serverUserName);
                        serverPassword = secretKeyService.getRealValueByWeb(serverPassword);
                        serverDestDir = serverDestDir.replace("\\", SLASH);
                        if (!serverDestDir.startsWith(SLASH)) {
                            serverDestDir = SLASH + serverDestDir;
                        }
                        if (!serverDestDir.endsWith(SLASH)) {
                            serverDestDir = serverDestDir + SLASH;
                        }
                        // 解密用户名和密码
                        //如果连接失败，则更改状态，然后跳过
                        String realServerPassword = AESUtil.aesDecrypt(serverPassword, AESUtil.key_pwd);
                        ShellUtil shell = new ShellUtil(serverIp, serverUserName, realServerPassword, 22, timeout);
                        client = shell.getClient();
                        conn = shell.connect(client);
                        if (null == conn) {
                            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.ConnectionFailure"));
                        }
                        break;
                    default:
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCBP"));
                }
            } else {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETBP"));
            }
            // 生成唯一标识
            String taskId = dateValue;

            // 创建并启动异步线程
            String finalStartTime = startTime + " 00:00:00";
            String finalEndTime = endTime + " 00:00:00";
            String finalServerUserName = serverUserName;
            String finalServerPassword = serverPassword;
            String finalServerDestDir = serverDestDir;
            // 插入记录
            DatabaseBackup backup = new DatabaseBackup();
            backup.setTaskId(dateValue);
            backup.setTaskId(dateValue);
            backup.setCreateTime(new Date());
            backup.setServerIp(serverIp);
            backup.setServerUserName(secretKeyService.enAnddeByServer(serverUserName, 1));
            backup.setServerPassword(secretKeyService.enAnddeByServer(serverPassword, 1));
            backup.setServerDestdir(serverDestDir);
            backup.setStatus("0");  //备份中
            backup.setType(type);
            Thread thread = new Thread(() -> {
                try {
                    // 开启新线程任务
                    threadExceptionOccurred.set(false);
                    dataBackupsService.insert(backup);
                    // 执行耗时任务
                    result[0] = dataBackupJdbcService.backup(finalStartTime, finalEndTime, dateValue, serverIp, finalServerUserName, finalServerPassword, finalServerDestDir, type, backup);
                    // 任务完成后从线程列表中移除该线程
                    threads.remove(taskId);
//                throw new RuntimeException("模拟异常");
                } catch (Exception e) {
                    threadExceptionOccurred.set(true);
                    // 记录异常信息
                    e.printStackTrace();
                    DatabaseBackup databaseBackup = new DatabaseBackup();
                    databaseBackup.setTaskId(taskId);
                    databaseBackup.setMessage(e.getMessage());
                    databaseBackup.setStatus("2"); //失败
                    dataBackupsService.updateBaseBackupsById(databaseBackup);
                    result[0].setCode(MessageEnum.FAIL.code());
                    result[0].setMsg(e.getMessage());
                }
            });
            thread.start();

            // 将唯一标识和对应的线程保存到线程列表中
            threads.put(taskId, thread);
            // 备份完毕保存备份信息
        } catch (Exception e) {
            if (null == requestCount || requestCount < FIGURE_3) {
                close(conn, client);
                requestCount = requestCount == null ? 0 : requestCount;
                requestCount = requestCount + 1;
                result[0] = backup(startTime, endTime, dateValue, serverIp, serverUserName, serverPassword, serverDestDir, type, requestCount, request);
            } else {
                logger.error("数据备份异常：error=>", e);
                String errorMsg = e.getMessage();
                if (e instanceof ServiceException) {
                    ServiceException ex = (ServiceException) e;
                    if (ex.getCode() == MessageEnum.DATA_BREAK.code()) {
                        errorMsg = localeMessage.getMessage("backup.ConnectionPasswordFailure");
                    }
                }else {
                    errorMsg = localeMessage.getMessage("backup.ConnectionPasswordFailure");
                }
                result[0].setCode(MessageEnum.FAIL.code());
                result[0].setMsg(errorMsg);
            }
        } finally {
            close(conn, client);
        }
        return result[0];
    }

    private void close(ClientSession conn,
                       SshClient client) {
        if (conn != null) {
            conn.close(false);
        }
        if (client != null) {
            try {
                client.close();
            } catch (IOException e) {
            }
        }
    }

    private Map<String, Thread> threads = new HashMap<>();
    AtomicBoolean threadExceptionOccurred = new AtomicBoolean(false);

    @PostMapping("/checkTask")
    public Result<?> checkTask(String dateValue) {
        // 根据唯一标识从线程列表中获取对应的线程
        Thread thread = threads.get(dateValue);
        boolean result = threadExceptionOccurred.get();
        if (result) {
            return new Result<>(MessageEnum.FAIL); // 线程异常结束
        }
        if (thread != null && thread.isAlive()) {
            return new Result<>(MessageEnum.SUCCESS, Double.parseDouble("0")); // 线程仍在运行，任务未完成
        } else {
            return new Result<>(MessageEnum.SUCCESS, Double.parseDouble("1")); // 线程不存在或已完成，任务已完成
        }
    }

    private Result<?> valitedOther(String serverUserName, String serverPassword, String serverDestDir, String serverIp) {

        if (StringUtils.isEmpty(serverUserName)) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.pleaseEnterUser"));
        }
        if (StringUtils.isEmpty(serverPassword)) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterPassword"));
        }
        if (StringUtils.isEmpty(serverIp)) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterIP"));
        } else {
            boolean matches = IPPoolUtil.isIp(serverIp);
            if (!matches) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
            }
        }
        if (StringUtils.isEmpty(serverDestDir)) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETBP"));
        }

        return null;
    }

    private Result<?> valitedDate(String startTime, String endTime, String dateValue) {

        if (StringUtils.isEmpty(startTime)) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterStart"));
        } else {
            boolean start = DateUtil.isLegalDate(startTime.length(), startTime, "yyyy-MM-dd");
            if (!start) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCST"));
            }
        }


        if (StringUtils.isEmpty(endTime)) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterEnd"));
        } else {
            boolean end = DateUtil.isLegalDate(endTime.length(), endTime, "yyyy-MM-dd");
            if (!end) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCET"));
            }
        }


        if (StringUtils.isEmpty(dateValue)) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PEET"));
        } else {
            //不为空
            boolean matches = dateValue.matches(BaseConstant.POSITIVE);
            if (!matches) {
                //是否正整数
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCET"));
            }
            //能否转成时间,不需要判断
//            boolean date = DateUtil.isLegalDate(dateValue.length(), dateValue, "yyyy-MM-dd HH:mm:ss");
//            if (!date){
//                return new Result<>(MessageEnum.FAIL,"请输入正确的执行时间");
//            }
        }

        return null;
    }

    /**
     * 取消数据备份
     *
     * @return
     */
    @PostMapping("/cancelBackup")
    public Result<?> cancelBackup(String filePath) {
        try {
            boolean isWindows = System.getProperty("os.name").toLowerCase().contains("windows");
            if (isWindows) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.WDNSCDB"));
            }

            List<String> pidList = DataBackupUtil.getPIDList("mysqldump");
            DataBackupUtil.killLinuxProcess(pidList);
            // 删除备份文件
            File file = new File(filePath);
            if (file.exists()) {
                file.delete();
            }
            dataBackupsService.updateByPath(filePath);
            return new Result<>(MessageEnum.SUCCESS);
        } catch (ParamException e) {
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        } catch (Exception e) {
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 数据备份下载验证
     *
     * @return
     */
    @PostMapping("/downloadVerify")
    
    public Result<?> downloadVerify(@RequestBody DatabaseBackup databaseBackup) {
        try {
            if (Objects.isNull(databaseBackup.getType())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.TBPCBE"));
            }
            if (databaseBackup.getType() < FIGURE_0 || databaseBackup.getType() > FIGURE_2) {

                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.TBPPVINWTR"));
            }
            DatabaseBackup bean = dataBackupsService.getById(databaseBackup.getTaskId());
            if (Objects.isNull(bean)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.TDDNEOHBDACBDA"));
            }
        } catch (Exception e) {
            logger.error("备份数据下载失败：{}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * 备份下载
     *
     * @return
     */
    @PostMapping("/download")
//    
    

    public void download(HttpServletResponse response, @RequestBody DatabaseBackup databaseBackup) {
        Session conn = null;
        try {
            if (databaseBackup.getType() == null) {
                throw new RuntimeException(localeMessage.getMessage("backup.TBPCBE"));
            }
            if (databaseBackup.getType() < FIGURE_0 || databaseBackup.getType() > FIGURE_2) {
                throw new RuntimeException(localeMessage.getMessage("backup.TBPPVINWTR"));
            }
            DatabaseBackup bean = dataBackupsService.getById(databaseBackup.getTaskId());
            if (Objects.isNull(bean)) {
                throw new RuntimeException(localeMessage.getMessage("backup.TDDNEOHBDACBDA"));
            }

            if (databaseBackup.getType() == FIGURE_0) {
                DataBackupUtil.downLoad(databaseBackup.getFilePath(), response);
            } else {
                /*String newRealServerPassword ="";
                try {
                    String realServerPassword = AESUtil.aesDecrypt(databaseBackup.getServerPassword(),AESUtil.key_pwd);
                    newRealServerPassword = AESUtil.aesDecrypt(realServerPassword,AESUtil.key_pwd);
                }catch (Exception e) {
                    newRealServerPassword = AESUtil.aesDecrypt(databaseBackup.getServerPassword(),AESUtil.key_pwd);
                }
                ShellUtil shell = new ShellUtil(databaseBackup.getServerIp(), databaseBackup.getServerUserName(), newRealServerPassword, 22, timeout);
                conn = shell.connect();
                if(null == conn){
                    throw new IOException(localeMessage.getMessage("backup.AFFTCTTS"));
                }
                File file = new File(backupPath);
                if (!file.exists()) {
                    boolean res = file.mkdir();
                    if (!res) {
                        logger.info("Unable to create temp dir: " + file.getAbsolutePath());
                        throw new IOException("Unable to create temp dir: " + file.getAbsolutePath());
                    }
                }
                String absolutePath = file.getAbsolutePath();
                ChannelSftp channelSftp = (ChannelSftp) conn.openChannel("sftp");
                // 远程连接
                channelSftp.connect();
                String localTargetDirectory = backupPath + File.separator + databaseBackup.getFileName();
                //\web\download\1\20211021194700_anmp.zip
                logger.error("backup_localTargetDirectory--->"+localTargetDirectory);
                logger.error("backup_databaseBackup.getFilePath()--->"+databaseBackup.getFilePath());
                channelSftp.get(databaseBackup.getFilePath(), absolutePath);
                downAddr = absolutePath+databaseBackup.getFileName();*/
                String downAddr = backupPath + File.separator + databaseBackup.getFileName();
                DataBackupUtil.downLoad(downAddr, response);
                /*download(response,databaseBackup);*/
                //下载完成后，删除该文件
                File downFile = new File(downAddr);
                if (downFile.exists()) {
                    downFile.delete();
                }
            }
        } catch (Exception e) {
            logger.error("备份数据下载失败：{}", e.getMessage(), e);
        } finally {
            if (null != conn) {
                try {
                    conn.disconnect();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }
    }

    /**
     * 远程备份下载
     *
     * @return
     */
    @PostMapping("/remoteDownload")
//    
    

    public Result<?> remoteDownload(@Validated({ValidationOrder.class, DefaultGroups.class}) @RequestBody DatabaseBackup databaseBackup) {
        Session conn = null;
        try {

            DatabaseBackup bean = dataBackupsService.getById(databaseBackup.getTaskId());
            if (Objects.isNull(bean)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.TDDNEOHBDACBDA"));
            }
            String filePath = databaseBackup.getFilePath();
            int count = dataBackupsService.getByPath(filePath);
            if (count == 0) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCFP"));
            }
            String username = secretKeyService.enAnddeByServer(databaseBackup.getServerUserName(), 2);
            String password = secretKeyService.enAnddeByServer(databaseBackup.getServerPassword(), 2);
            String realServerPassword = password;
            try {
                // 加上 try 防止报错
                realServerPassword = AESUtil.aesDecrypt(password, AESUtil.key_pwd);
            } catch (Exception e) {
                realServerPassword = password;
            }
            BackShellUtil shell = new BackShellUtil(databaseBackup.getServerIp(), username, realServerPassword, 22, timeout);
            conn = shell.connect();
            if (null == conn) {
                throw new IOException(localeMessage.getMessage("backup.FTCTTFSACNLD"));
            }
            File file = new File(backupPath);
            if (!file.exists()) {
                boolean res = file.mkdir();
                if (!res) {
                    logger.info("Unable to create temp dir: " + file.getAbsolutePath());
                    throw new IOException("Unable to create temp dir: " + file.getAbsolutePath());
                }
            }
            String absolutePath = file.getAbsolutePath();
            ChannelSftp channelSftp = (ChannelSftp) conn.openChannel("sftp");
            // 远程连接
            channelSftp.connect();
            String localTargetDirectory = backupPath + File.separator + databaseBackup.getFileName();
            //\web\download\1\20211021194700_anmp.zip
            logger.error("backup_localTargetDirectory--->" + localTargetDirectory);
            logger.error("backup_databaseBackup.getFilePath()--->" + databaseBackup.getFilePath());
            try {
                channelSftp.get(databaseBackup.getFilePath(), absolutePath);
            } catch (Exception e) {
                throw new Exception(localeMessage.getMessage("backup.TDDNEOHBDACNLBD"));
            }
            String downAddr = absolutePath + File.separator + databaseBackup.getFileName();
            /*DataBackupUtil.downLoad(downAddr, response);*/
                /*databaseBackup.setType(0);
                databaseBackup.setFilePath(downAddr);
                download(response,databaseBackup);*/
            //下载完成后，删除该文件
                /*File downFile = new File(downAddr);
                if (downFile.exists()){
                    downFile.delete();
                }*/
            databaseBackup.setFileName(databaseBackup.getFileName());
            databaseBackup.setFilePath(downAddr);
            return new Result<>(MessageEnum.SUCCESS, databaseBackup);
        } catch (Exception e) {
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        } finally {
            if (null != conn) {
                try {
                    conn.disconnect();
                } catch (Exception e) {
                    return new Result<>(MessageEnum.FAIL, e.getMessage());
                }
            }
        }
    }

    public static void main(String[] args) {
        String f = "3 0 0";
        Integer integer = Integer.valueOf(f);
        System.out.println(integer);
    }

    @PostMapping("/list")
    

    public Result<?> list(Integer pageNo, Integer pageSize, HttpServletRequest request) {
        try {
            if (pageNo == null) {
                pageNo = 1;
            }
            if (pageSize == null) {
                pageSize = 10;
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            PageList<DatabaseBackup> list = dataBackupsService.list(pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<DatabaseBackup>(list), pageSize));
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("获取备份记录列表失败：{}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/delete")
    public Result<?> deleteBackups(String id) {
        Connection conn = null;
        Session session = null;
        try {
            if (id == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterId"));
            }
            DatabaseBackup bean = dataBackupsService.getById(id);
            if (bean == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.TDHBDACBDA"));
            }
            String filePath = bean.getFilePath();
            if (!ObjectUtils.isEmpty(filePath)) {
                if (bean.getType() == 0) {
                    ///web/bakup/20210906152753_anmp.zip
                    String[] pathArr = filePath.split("_");
                    if (pathArr.length > 1) {
                        String path = pathArr[0];
                        File file = new File(path);
                        if (null != file.listFiles() && file.listFiles().length > 0) {
                            for (File chirldFile : file.listFiles()) {
                                if (chirldFile.exists()) {
                                    if (null != chirldFile.listFiles() && chirldFile.listFiles().length > 0) {
                                        for (File newChirldFile : chirldFile.listFiles()) {
                                            newChirldFile.delete();
                                        }
                                    }
                                    chirldFile.delete();
                                }
                            }
                        }
                        if (file.exists()) {
                            file.delete();
                        }
                    }
                    File file = new File(bean.getFilePath());
                    if (file.exists()) {
                        file.delete();
                    }

                } else {
                    //删除远程备份文件
                /*conn = new Connection(bean.getServerIp());
                conn.connect();
                boolean isAuthenticated = conn.authenticateWithPassword(bean.getServerUserName(), AESUtil.aesDecrypt(bean.getServerPassword(),AESUtil.key_pwd));
                if (isAuthenticated == false) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.AFFTCTTS"));
                }*/
                /*String password = bean.getServerUserName();
                String userName = bean.getServerPassword();
                // 解密用户名和密码
                userName = Sm2Utils.decryptKey(userName, Sm2Utils.privateKey, Sm2Utils.publicKey);
                password = Sm2Utils.decryptKey(password, Sm2Utils.privateKey, Sm2Utils.publicKey);
                ShellUtil shell = new ShellUtil(bean.getServerIp(), userName, password, 22, timeout);
                session = shell.connect();
                if (StringUtils.isNotBlank(bean.getFilePath())
                        &&!bean.getFilePath().startsWith("./*")
                        &&!bean.getFilePath().startsWith("/*")){
                    shell.execCommand(session,"rm -f "+bean.getFilePath());
                }*/
                    String password = "";
                    String userName = "";
                    try {
                        password = secretKeyService.enAnddeByServer(bean.getServerPassword(), 2);
                        userName = secretKeyService.enAnddeByServer(bean.getServerUserName(), 2);
                        password = AESUtil.aesDecrypt(password, AESUtil.key_pwd);
                    } catch (Exception e) {
                        logger.error("密码解析失败了 error=> ", e);
                    }
                    BackShellUtil shell = new BackShellUtil(bean.getServerIp(), userName, password, 22, timeout);
                    session = shell.connect();
                    if (null == session) {
                        throw new IOException(localeMessage.getMessage("backup.ConnectionFailure"));
                    }
                    if (StringUtils.isNotBlank(bean.getFilePath())
                            && !bean.getFilePath().startsWith("./*")
                            && !bean.getFilePath().startsWith("/*")) {
                        shell.execCommand(session, "rm -f " + bean.getFilePath());
                    }

                }

            }
            LogContent data = new LogContent();
            data.setId(id != null ? String.valueOf(id) : "");
            data.setName(sysAuditLogQueryService.queryNameById("database_backup", "file_path", "task_id", id));
            dataBackupsService.delete(id);

            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("删除备份记录失败：{}", e.getMessage(), e);
            return new Result<>(MessageEnum.SYS_ERROR.code(), e.getMessage());
        } finally {
            if (null != conn) {
                try {
                    conn.close();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
            if (null != session) {
                try {
                    session.connect();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }
    }

    @PostMapping("/getPercent")
    

    public Result<?> getPercent(String dateValue) {
        try {
            String value = dataBackupJdbcService.getPercent(dateValue);
            return new Result<>(MessageEnum.SUCCESS, Double.parseDouble(value));
        } catch (Exception e) {
            logger.error("获取备份百分比失败：{}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 拉取sql文件并压缩sql文件为zip文件
     *
     * @throws IOException IO异常
     */
    public boolean exportDatabaseToolZip(String ip, String userName, String password, String databaseName,
                                         String savePath, String fileName) throws InterruptedException {

        InputStream is = null;
        OutputStream os = null;
        ZipOutputStream zos = null;

        logger.info("url:{},userName:{},password:{},databaseName{},savePath:{},fileName:{}", ip, userName, password,
                databaseName, savePath, fileName);
        File saveFile = new File(savePath);
        if (!saveFile.exists()) {// 如果目录不存在
            saveFile.mkdirs();// 创建文件夹
        }
        if (!savePath.endsWith(File.separator)) {
            savePath = savePath + File.separator;
        }

        // 构建导出sql命令：此处的数据库及其名称需要事先定义好

        try {

            // 执行导出
            Process process = Runtime.getRuntime().exec(
                    " mysqldump -h" + ip + " -u" + userName + " -p" + password + " --set-charset=UTF8 " + databaseName);

            // 获取输入流，到了这一步基本完成了，如果只需要sql文本文件，这此时就可以自己将输入流读取为文本，不需要在进行下面的操作
            is = process.getInputStream();

            os = new FileOutputStream(savePath + fileName.concat(".gz"));

            // 压缩
            zos = new ZipOutputStream(os);

            // 这个是压缩sql文件，利用文件名创建条目sqlname以.sql结尾
            ZipEntry zipEntry = new ZipEntry(savePath + fileName);

            // 放进Entry
            zos.putNextEntry(zipEntry);
            // 读取完后无数据，即为-1
            int count = -1;

            // 每次读取16MB，内存能够支持，这里是依次写入，而不是一次性写入
            byte[] bytes = new byte[1024 * 8 * 2];

            // 每次写16MB
            while ((count = is.read(bytes)) != -1) {

                // 写一次刷一次
                zos.write(bytes, 0, count);
                zos.flush();
            }

        } catch (IOException e) {
            logger.info("---------------------------------------IOException-----------------");
            e.printStackTrace();
            // 日志记录
        } catch (Exception e) {
            logger.info("---------------------------------------Exception-----------------");
            e.printStackTrace();
            // 日志记录
        } finally {

            // 关闭流，注意顺序，一旦错了，会出现意想不到的错误。
            DataBackupUtil.close(zos, os, is);
        }

        return true;
    }

}
