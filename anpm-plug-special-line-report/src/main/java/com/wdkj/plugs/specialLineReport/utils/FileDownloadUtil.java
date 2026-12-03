package com.wdkj.plugs.specialLineReport.utils;

import com.jcraft.jsch.*;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * 文件下载工具类，支持本地和远程服务器文件下载
 */
public class FileDownloadUtil {
    private static final Logger logger = LoggerFactory.getLogger(FileDownloadUtil.class);

    /**
     * 下载文件，根据服务器IP判断是本地下载还是远程下载
     *
     * @param serverIP 服务器IP
     * @param serverAccount 服务器账号
     * @param serverPassword 服务器密码
     * @param remoteFilePath 远程文件路径
     * @param localFilePath 本地文件路径
     * @return 是否下载成功
     */
    public static boolean downloadFile(String serverIP, String serverAccount, String serverPassword, Integer serverPort,
                                      String remoteFilePath, String localFilePath) {
        logger.info("文件服务器类型: {}, 服务器IP: {}", StringUtils.isEmpty(serverIP) ? "本地服务器" : "远程服务器", serverIP);
        
        try {
            // 如果serverIP为空，则认为是本地文件
            if (StringUtils.isEmpty(serverIP)) {
                return downloadFromLocalServer(remoteFilePath, localFilePath);
            } else {
                return downloadFromRemoteServer(serverIP, serverAccount, serverPassword,serverPort, remoteFilePath, localFilePath);
            }
        } catch (Exception e) {
            logger.error("文件下载失败: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * 从本地服务器下载文件
     *
     * @param sourcePath 源文件路径
     * @param targetPath 目标文件路径
     * @return 是否下载成功
     */
    public static boolean downloadFromLocalServer(String sourcePath, String targetPath) {
        logger.info("从本地服务器下载文件: {} -> {}", sourcePath, targetPath);
        try {
            File sourceFile = new File(sourcePath);
            if (!sourceFile.exists()) {
                logger.error("源文件不存在: {}", sourcePath);
                return false;
            }
            
            // 确保目标文件的目录存在
            File targetFile = new File(targetPath);
            File parentDir = targetFile.getParentFile();
            if (parentDir != null && !parentDir.exists()) {
                parentDir.mkdirs();
            }
            
            // 复制文件
            Files.copy(sourceFile.toPath(), targetFile.toPath());
            
            // 验证文件是否复制成功
            if (targetFile.exists() && targetFile.length() > 0) {
                logger.info("本地文件下载成功: {}", targetPath);
                return true;
            } else {
                logger.error("本地文件下载失败: 目标文件不存在或大小为0");
                return false;
            }
        } catch (Exception e) {
            logger.error("本地文件下载失败: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * 从远程服务器下载文件
     *
     * @param serverIP 服务器IP
     * @param serverAccount 服务器账号
     * @param serverPassword 服务器密码
     * @param remoteFilePath 远程文件路径
     * @param localFilePath 本地文件路径
     * @return 是否下载成功
     */
    private static boolean downloadFromRemoteServer(String serverIP, String serverAccount, String serverPassword,Integer serverPort,
                                                  String remoteFilePath, String localFilePath) {
        logger.info("准备从远程服务器下载文件: {}, 用户: {}", serverIP, serverAccount);
        
        // 创建本地文件目录
        File localFile = new File(localFilePath);
        if (localFile.getParentFile() != null && !localFile.getParentFile().exists()) {
            localFile.getParentFile().mkdirs();
        }
        
        // 检测操作系统类型
        boolean isWindows = System.getProperty("os.name").toLowerCase().contains("win");
        logger.info("操作系统类型: {}", System.getProperty("os.name"));
        
        if (isWindows) {
            return downloadFromRemoteServerOnWindows(serverIP, serverAccount, serverPassword,serverPort, remoteFilePath, localFilePath);
        } else {
            return downloadFromRemoteServerOnLinux(serverIP, serverAccount, serverPassword,serverPort, remoteFilePath, localFilePath);
        }
    }
    
    /**
     * 在Windows环境下从远程服务器下载文件
     */
    private static boolean downloadFromRemoteServerOnWindows(String serverIP, String serverAccount, String serverPassword,Integer serverPort,
                                                           String remoteFilePath, String localFilePath) {
        logger.info("在Windows环境下从远程服务器下载文件");
        
        try {
            // 使用JSch库进行SFTP下载
            JSch jsch = new JSch();
            Session session = null;
            ChannelSftp channelSftp = null;
            
            try {
                logger.info("创建SSH会话: {}@{}", serverAccount, serverIP);
                session = jsch.getSession(serverAccount, serverIP, serverPort);
                session.setPassword(serverPassword);
                
                // 禁用严格的主机密钥检查
                Properties config = new Properties();
                config.put("StrictHostKeyChecking", "no");
                session.setConfig(config);
                
                logger.info("连接到服务器...");
                session.connect(30000);  // 30秒超时
                logger.info("连接成功");
                
                // 打开SFTP通道
                Channel channel = session.openChannel("sftp");
                channel.connect(30000);
                channelSftp = (ChannelSftp) channel;
                logger.info("SFTP通道已打开");
                
                // 下载文件
                logger.info("下载文件: {} 到 {}", remoteFilePath, localFilePath);
                try (OutputStream outputStream = new FileOutputStream(localFilePath)) {
                    channelSftp.get(remoteFilePath, outputStream);
                }
                
                // 验证文件是否下载成功
                File file = new File(localFilePath);
                if (file.exists() && file.length() > 0) {
                    logger.info("文件下载成功: {}", localFilePath);
                    return true;
                } else {
                    logger.error("文件下载失败: 文件大小为0或不存在");
                    return false;
                }
            } finally {
                if (channelSftp != null) {
                    channelSftp.exit();
                }
                if (session != null && session.isConnected()) {
                    session.disconnect();
                }
            }
        } catch (Exception e) {
            logger.error("Windows环境下远程文件下载失败: {}", e.getMessage(), e);
            
            // 如果JSch下载失败，尝试使用PowerShell方法
            return downloadWithPowerShell(serverIP, serverAccount, serverPassword, remoteFilePath, localFilePath);
        }
    }
    
    /**
     * 使用PowerShell从远程服务器下载文件
     */
    private static boolean downloadWithPowerShell(String serverIP, String serverAccount, String serverPassword,
                                               String remoteFilePath, String localFilePath) {
        logger.info("尝试使用PowerShell下载文件");
        
        try {
            // 创建PowerShell脚本文件
            File psFile = File.createTempFile("download_", ".ps1");
            try (FileWriter writer = new FileWriter(psFile)) {
                writer.write("$ProgressPreference = 'SilentlyContinue'\r\n"); // 禁用进度条以提高性能
                writer.write("$ErrorActionPreference = 'Stop'\r\n"); // 遇到错误时停止
                writer.write("try {\r\n");
                writer.write("    # 创建凭证\r\n");
                writer.write("    $secpasswd = ConvertTo-SecureString '" + serverPassword + "' -AsPlainText -Force\r\n");
                writer.write("    $cred = New-Object System.Management.Automation.PSCredential ('" + serverAccount + "', $secpasswd)\r\n");
                
                writer.write("    # 方法1: 尝试使用SSH.NET库\r\n");
                writer.write("    try {\r\n");
                writer.write("        Add-Type -Path \"$env:ProgramFiles\\WindowsPowerShell\\Modules\\Posh-SSH\\SSH.NET.dll\" -ErrorAction SilentlyContinue\r\n");
                writer.write("        $sessionOptions = New-Object Renci.SshNet.ConnectionInfo('" + serverIP + "', 22, '" + serverAccount + "', (New-Object Renci.SshNet.PasswordAuthenticationMethod('" + serverAccount + "', '" + serverPassword + "')))\r\n");
                writer.write("        $sftpClient = New-Object Renci.SshNet.SftpClient($sessionOptions)\r\n");
                writer.write("        $sftpClient.Connect()\r\n");
                writer.write("        $sftpClient.DownloadFile('" + remoteFilePath + "', '" + localFilePath + "')\r\n");
                writer.write("        $sftpClient.Disconnect()\r\n");
                writer.write("        if (Test-Path '" + localFilePath + "') { if ((Get-Item '" + localFilePath + "').Length -gt 0) { exit 0 } }\r\n");
                writer.write("    } catch {\r\n");
                writer.write("        Write-Host \"SSH.NET download failed: $_\"\r\n");
                writer.write("    }\r\n");
                
                writer.write("    # 方法2: 尝试使用HTTP协议\r\n");
                writer.write("    try {\r\n");
                writer.write("        $url = 'http://" + serverIP + remoteFilePath + "'\r\n");
                writer.write("        Write-Host \"Trying HTTP download from $url\"\r\n");
                writer.write("        Invoke-WebRequest -Uri $url -OutFile '" + localFilePath + "' -Credential $cred -UseBasicParsing -TimeoutSec 30\r\n");
                writer.write("        if (Test-Path '" + localFilePath + "') { if ((Get-Item '" + localFilePath + "').Length -gt 0) { exit 0 } }\r\n");
                writer.write("    } catch {\r\n");
                writer.write("        Write-Host \"HTTP download failed: $_\"\r\n");
                writer.write("    }\r\n");
                
                writer.write("    # 方法3: 尝试使用Windows内置curl.exe\r\n");
                writer.write("    try {\r\n");
                writer.write("        Write-Host \"Trying curl.exe download\"\r\n");
                writer.write("        curl.exe -k -u \"" + serverAccount + ":" + serverPassword + "\" --connect-timeout 30 -m 60 -o \"" + localFilePath + "\" \"http://" + serverIP + remoteFilePath + "\"\r\n");
                writer.write("        if ($LASTEXITCODE -eq 0) { if (Test-Path '" + localFilePath + "') { if ((Get-Item '" + localFilePath + "').Length -gt 0) { exit 0 } } }\r\n");
                writer.write("    } catch {\r\n");
                writer.write("        Write-Host \"curl.exe download failed: $_\"\r\n");
                writer.write("    }\r\n");
                
                writer.write("    # 方法4: 尝试使用.NET WebClient\r\n");
                writer.write("    try {\r\n");
                writer.write("        Write-Host \"Trying WebClient download\"\r\n");
                writer.write("        $webClient = New-Object System.Net.WebClient\r\n");
                writer.write("        $webClient.Credentials = $cred\r\n");
                writer.write("        $webClient.DownloadFile(\"http://" + serverIP + remoteFilePath + "\", \"" + localFilePath + "\")\r\n");
                writer.write("        if (Test-Path '" + localFilePath + "') { if ((Get-Item '" + localFilePath + "').Length -gt 0) { exit 0 } }\r\n");
                writer.write("    } catch {\r\n");
                writer.write("        Write-Host \"WebClient download failed: $_\"\r\n");
                writer.write("    }\r\n");
                
                writer.write("    # 所有方法都失败了\r\n");
                writer.write("    throw \"All download methods failed\"\r\n");
                writer.write("} catch {\r\n");
                writer.write("    Write-Error \"Failed to download file: $_\"\r\n");
                writer.write("    exit 1\r\n");
                writer.write("}\r\n");
            }
            
            // 构建PowerShell命令
            List<String> fullCommand = new ArrayList<>();
            fullCommand.add("powershell.exe");
            fullCommand.add("-ExecutionPolicy");
            fullCommand.add("Bypass");
            fullCommand.add("-File");
            fullCommand.add(psFile.getAbsolutePath());
            
            logger.info("在Windows上使用PowerShell执行文件下载");
            ProcessBuilder pb = new ProcessBuilder(fullCommand);
            Process process = pb.start();
            
            // 等待命令执行完成
            int exitCode = process.waitFor();
            
            // 删除PowerShell脚本文件
            if (psFile.exists()) {
                psFile.delete();
                logger.info("删除PowerShell脚本文件: {}", psFile.getAbsolutePath());
            }
            
            // 检查下载结果
            File file = new File(localFilePath);
            if (exitCode == 0 && file.exists() && file.length() > 0) {
                logger.info("PowerShell下载成功: {}", localFilePath);
                return true;
            } else {
                logger.error("PowerShell下载失败, 退出代码: {}", exitCode);
                return false;
            }
        } catch (Exception e) {
            logger.error("PowerShell下载失败: {}", e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * 在Linux环境下从远程服务器下载文件
     */
    private static boolean downloadFromRemoteServerOnLinux(String serverIP, String serverAccount, String serverPassword, Integer serverPort,
                                                         String remoteFilePath, String localFilePath) {
        logger.info("在Linux环境下从远程服务器下载文件");
        return downloadWithJSch(serverIP, serverAccount, serverPassword, serverPort, remoteFilePath, localFilePath);
    }
    
    /**
     * 使用JSch库从远程服务器下载文件
     */
    private static boolean downloadWithJSch(String serverIP, String serverAccount, String serverPassword,Integer serverPort,
                                         String remoteFilePath, String localFilePath) {
        logger.info("尝试使用JSch库下载文件");
        
        JSch jsch = new JSch();
        Session session = null;
        ChannelSftp channelSftp = null;
        
        try {
            logger.info("创建SSH会话: {}@{}", serverAccount, serverIP);
            session = jsch.getSession(serverAccount, serverIP, serverPort);
            session.setPassword(serverPassword);
            
            // 禁用严格的主机密钥检查
            Properties config = new Properties();
            config.put("StrictHostKeyChecking", "no");
            session.setConfig(config);
            
            logger.info("连接到服务器...");
            session.connect(30000);  // 30秒超时
            logger.info("连接成功");
            
            // 打开SFTP通道
            Channel channel = session.openChannel("sftp");
            channel.connect(30000);
            channelSftp = (ChannelSftp) channel;
            logger.info("SFTP通道已打开");
            
            // 下载文件
            logger.info("下载文件: {} 到 {}", remoteFilePath, localFilePath);
            try (OutputStream outputStream = new FileOutputStream(localFilePath)) {
                channelSftp.get(remoteFilePath, outputStream);
            }
            
            // 验证文件是否下载成功
            File file = new File(localFilePath);
            if (file.exists() && file.length() > 0) {
                logger.info("JSch下载成功: {}", localFilePath);
                return true;
            } else {
                logger.error("JSch下载失败: 文件大小为0或不存在");
                return false;
            }
        } catch (Exception e) {
            logger.error("JSch下载失败: {}", e.getMessage(), e);
            return false;
        } finally {
            if (channelSftp != null) {
                channelSftp.exit();
            }
            if (session != null && session.isConnected()) {
                session.disconnect();
            }
        }
    }
}
