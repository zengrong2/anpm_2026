package com.wdkj.plugs.specialLineReport.utils;

import com.jcraft.jsch.ChannelExec;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.Session;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.ip.IpVerify;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

/**
 * @description:
 * @author: qianghaohao
 * @time: 2021/3/28
 */
public class BackShellUtil {
    private static Logger logger = LoggerFactory.getLogger(BackShellUtil.class);
    private String host;
    private String username;
    private String password;
    private int port = 22;
    private int timeout = 60 * 60 * 1000;

    public BackShellUtil(String host, String username, String password, int port, int timeout) {
        this.host = host;
//        this.host = getHostAddress(host);
        this.username = username;
        this.password = password;
        this.port = port;
        this.timeout = timeout;
    }

    public BackShellUtil(String host, String username, String password) {
        this.host = host;
//        this.host = getHostAddress(host);
        this.username = username;
        this.password = password;
    }

    private String getHostAddress(String hostAddress) {
        String resultHost = hostAddress;
        if (IpVerify.verifyIPv4(hostAddress)) {
            resultHost = hostAddress;
        } else {
            if (!resultHost.startsWith("[")) {
                resultHost = "[" + resultHost;
            }
            if (!resultHost.endsWith("]")) {
                resultHost = resultHost + "]";
            }
        }
        return resultHost;
    }

    @SuppressWarnings("unused")
    public Session connect() {
        JSch jSch = new JSch();
        JSch.setLogger(new com.jcraft.jsch.Logger() {
            @Override
            public boolean isEnabled(int i) {
                return true;
            }

            @Override
            public void log(int i, String s) {
                logger.info(s);
            }
        });
        Session session = null;
        try {
            // 1. 获取 ssh session
            logger.info("尝试连接到服务器: {}, 用户: {}, 端口: {}", host, username, port);
            session = jSch.getSession(username, host, port);
            session.setPassword(password);
            session.setTimeout(timeout);
            
            // 设置SSH连接的一些属性
            java.util.Properties config = new java.util.Properties();
            // 完全禁用主机密钥验证
            config.put("StrictHostKeyChecking", "no");
            config.put("PreferredAuthentications", "password");
            config.put("VerifyHostKeyDNS", "no");
            config.put("HashKnownHosts", "no");
            config.put("UserKnownHostsFile", "/dev/null");
            
            // 添加更多的加密算法选项，解决算法协商失败问题
            // 密钥交换算法
            config.put("kex", "diffie-hellman-group1-sha1,diffie-hellman-group14-sha1,diffie-hellman-group-exchange-sha1,diffie-hellman-group-exchange-sha256,ecdh-sha2-nistp256,ecdh-sha2-nistp384,ecdh-sha2-nistp521,curve25519-sha256@libssh.org,curve25519-sha256");
            
            // 主机密钥算法
            config.put("server_host_key", "ssh-rsa,ssh-dss,ecdsa-sha2-nistp256,ecdsa-sha2-nistp384,ecdsa-sha2-nistp521,ssh-ed25519,rsa-sha2-256,rsa-sha2-512");
            
            // 加密算法
            String ciphers = "aes128-ctr,aes192-ctr,aes256-ctr,aes128-gcm@openssh.com,aes256-gcm@openssh.com,";
            ciphers += "3des-ctr,arcfour,arcfour128,arcfour256,";
            ciphers += "aes128-cbc,3des-cbc,blowfish-cbc,aes192-cbc,aes256-cbc,";
            ciphers += "chacha20-poly1305@openssh.com";
            config.put("cipher.s2c", ciphers);
            config.put("cipher.c2s", ciphers);
            
            // MAC算法
            String macs = "hmac-md5,hmac-sha1,hmac-sha2-256,hmac-sha2-512,";
            macs += "hmac-sha1-96,hmac-md5-96,";
            macs += "hmac-md5-etm@openssh.com,hmac-sha1-etm@openssh.com,";
            macs += "hmac-sha2-256-etm@openssh.com,hmac-sha2-512-etm@openssh.com";
            config.put("mac.s2c", macs);
            config.put("mac.c2s", macs);
            
            // 启用所有算法
            config.put("CheckKexes", "diffie-hellman-group1-sha1");
            config.put("CheckCiphers", "aes128-cbc,3des-cbc,blowfish-cbc");
            config.put("CheckMacs", "hmac-md5,hmac-sha1,hmac-sha1-96,hmac-md5-96");
            
            logger.info("已配置多种加密算法以解决算法协商问题");
            
            session.setConfig(config);
            
            logger.info("开始连接到服务器...");
            session.connect(30000);  // 连接超时时间30秒
            logger.info("成功连接到服务器: {}", host);
            
            if (null == session || !session.isConnected()) {
                logger.error("会话创建成功但未连接");
                return null;
            }
        } catch (com.jcraft.jsch.JSchException e) {
            logger.error("连接到服务器时出错: {} - {}", e.getClass().getName(), e.getMessage());
            logger.error("详细错误信息", e);
            if (e.getMessage().contains("Auth fail")) {
                logger.error("认证失败，请检查用户名和密码");
            } else if (e.getMessage().contains("connect") || e.getMessage().contains("timeout")) {
                logger.error("连接超时，请检查网络和服务器状态");
            } else if (e.getMessage().contains("UnknownHostKey") || e.getMessage().contains("HostKey")) {
                logger.error("主机密钥验证失败");
            } else if (e.getMessage().contains("Algorithm negotiation fail")) {
                logger.error("算法协商失败，可能是加密算法不兼容");
            }
            return null;
        } catch (Exception e) {
            logger.error("连接时发生意外错误: {} - {}", e.getClass().getName(), e.getMessage());
            logger.error("详细错误信息", e);
            return null;
        }
        return session;
    }


    /**
     * 如果需要后台执行某个命令，不能直接 <命令> + & 的方式执行，这样在 JSch 中不生效，需要写成这样的格式：<命令> > /dev/null 2>&1 &。
     * 比如要后台执行 sleep 60，需要写成 sleep 60 > /dev/null 2>&1
     *
     * @param cmd
     * @return
     */
    public Result execCommand(Session session, String cmd) {
        ChannelExec channelExec = null;
        BufferedReader inputStreamReader = null;
        BufferedReader errInputStreamReader = null;
        StringBuilder runLog = new StringBuilder("");
        StringBuilder errLog = new StringBuilder("");
        try {
            // 1. 获取 ssh session
            // 2. 通过 exec 方式执行 shell 命令
            channelExec = (ChannelExec) session.openChannel("exec");
            channelExec.setCommand(cmd);
//            channelExec.setPty(true);
//            channelExec.setPtySize(80, 24, 1024, 768);
            channelExec.connect();  // 执行命令
            // 3. 获取标准输入流
            inputStreamReader = new BufferedReader(new InputStreamReader(channelExec.getInputStream()));
            // 4. 获取标准错误输入流
            errInputStreamReader = new BufferedReader(new InputStreamReader(channelExec.getErrStream()));
            // 5. 记录命令执行 log
            String line = null;
            while ((line = inputStreamReader.readLine()) != null) {
                runLog.append(line).append("\n");
            }
            // 6. 记录命令执行错误 log
            String errLine = null;
            while ((errLine = errInputStreamReader.readLine()) != null) {
                errLog.append(errLine).append("\n");
            }
            // 7. 输出 shell 命令执行日志
//            System.out.println("exitStatus=" + channelExec.getExitStatus() + ", openChannel.isClosed="
//                    + channelExec.isClosed());
//            System.out.println("命令执行完成，执行日志如下:");
//            System.out.println(runLog.toString());
//            System.out.println("命令执行完成，执行错误日志如下:");
//            System.out.println(errLog.toString());
        } catch (Exception e) {
            return new Result(MessageEnum.FAIL, "服务器" + host + "获取命令失败");
        } finally {
            try {
                if (inputStreamReader != null) {
                    inputStreamReader.close();
                }
                if (errInputStreamReader != null) {
                    errInputStreamReader.close();
                }
                if (channelExec != null) {
                    channelExec.disconnect();
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        return new Result(MessageEnum.SUCCESS, "执行状态为" + (channelExec.getExitStatus() == 0 ? "成功" : "失败"), runLog.toString());
    }

    public static void main(String[] args) {

    }
}
