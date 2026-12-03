package com.wdkj.plugs.virt.service.impl;

import com.wdkj.plugs.exception.BusinessException;
import com.wdkj.plugs.model.po.VirtHostConfigPO;
import com.wdkj.plugs.model.vo.virt.VirtHostConfigVo;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;
import com.wdkj.plugs.virt.dao.mysql.VirtHostConfigMapper;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.Resource;
import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Date;
import java.util.Objects;


/**
 * 虚拟机配置 服务实现类
 *
 * @author zhengxingquan
 * @since 2023-11-28
 */
@Service
public class VirtHostConfigUploadFileServiceImpl implements IVirtHostConfigUploadFileService {


    @Resource
    private VirtHostConfigMapper virtHostConfigMapper;

    private static Logger log = LoggerFactory.getLogger(VirtHostConfigUploadFileServiceImpl.class);

    @Value("${anpm.upload.path:/web/upload}")
    private String virtHostFilePath;

    /***
     *   具体的文件夹
     */
    private final String virtHostFileDirectory = "virthostfile";

    /***
     *  cacert.pem 服务器公钥
     *  clientcert.pem 客户端公钥
     *  clientkey.pem 客户端私钥
     */
    private static final String[] fileNames = {"cacert.pem", "clientcert.pem", "clientkey.pem"};


    public void createFileDirectory() {
        Path path = Paths.get(virtHostFilePath, virtHostFileDirectory);
        File file = path.toFile();
        if (file.isDirectory()) {
            if (!file.exists()) {
                file.mkdirs();
            }
        } else {
            if (!file.getParentFile().exists()) {
                file.getParentFile().mkdirs();
            }
        }
    }

    @Override
    public void settingFileName(VirtHostConfigPO data, VirtHostConfigVo configVo) {
        if (StringUtils.isNotBlank(data.getServerPublicKeyFile())) {
            configVo.setServerPublicKeyFile(fileNames[0]);
        }
        if (StringUtils.isNotBlank(data.getClientPrivateKeyFile())) {
            configVo.setClientPrivateKeyFile(fileNames[2]);
        }
        if (StringUtils.isNotBlank(data.getClientPublicKeyFile())) {
            configVo.setClientPublicKeyFile(fileNames[1]);
        }
    }

    @Override
    public void uploadFile(VirtHostConfigPO po, VirtHostConfigUploadFileServiceImpl.ServerFile serverFile) {
        log.info("上传文件路径为：{}", virtHostFilePath);
        if (StringUtils.isBlank(virtHostFilePath)) {
            log.error("上传文件路径为null");
            return;
        }
        // 同时为空，就不用修改了
        if (serverFile.getClientPrivateKeyFile() == null &&
                serverFile.getClientPublicKeyFile() == null &&
                serverFile.getServerPublicKeyFile() == null) {
            return;
        }
        // 创建服务器文件目录
        createFileDirectory();
        // 上传文件
        uploadFileToServer(po, serverFile);
        if (serverFile.getClientPrivateKeyFile() != null ||
                serverFile.getClientPublicKeyFile() != null ||
                serverFile.getServerPublicKeyFile() != null) {
            // 更新数据
            VirtHostConfigPO configPO = new VirtHostConfigPO();
            configPO.setId(po.getId());
            configPO.setServerPublicKeyFile(po.getServerPublicKeyFile());
            configPO.setClientPublicKeyFile(po.getClientPublicKeyFile());
            configPO.setClientPrivateKeyFile(po.getClientPrivateKeyFile());
            virtHostConfigMapper.updateByPrimaryKeyBySelective(configPO);
        }

    }

    @Override
    public void deleteFile(VirtHostConfigPO beforePo) {
        log.info("上传文件路径为：{}", virtHostFilePath);
        if (StringUtils.isBlank(virtHostFilePath)) {
            log.error("上传文件路径为null");
            return;
        }
        // 删除务器公钥File对象
        if(StringUtils.isNotBlank(beforePo.getServerPublicKeyFile())){
            File serverPublicKeyFile = new File(beforePo.getServerPublicKeyFile());
            // 检查文件是否存在
            if (serverPublicKeyFile.exists()) {
                // 尝试删除文件
                boolean isDeleted = serverPublicKeyFile.delete();
                if (isDeleted) {
                    log.info("文件删除成功");
                } else {
                    log.info("文件删除失败");
                }
            } else {
                log.info("文件不存在");
            }
        }
        if(StringUtils.isNotBlank(beforePo.getClientPublicKeyFile())){
            // 删除客户端公钥File对象
            File clientPublicKeyFile = new File(beforePo.getClientPublicKeyFile());
            // 检查文件是否存在
            if (clientPublicKeyFile.exists()) {
                // 尝试删除文件
                boolean isDeleted = clientPublicKeyFile.delete();
                if (isDeleted) {
                    log.info("文件删除成功");
                } else {
                    log.info("文件删除失败");
                }
            } else {
                log.info("文件不存在");
            }
        }

        if(StringUtils.isNotBlank(beforePo.getClientPrivateKeyFile())){
            // 删除客户端私钥File对象
            File clientPrivateKeyFile = new File(beforePo.getClientPrivateKeyFile());
            // 检查文件是否存在
            if (clientPrivateKeyFile.exists()) {
                // 尝试删除文件
                boolean isDeleted = clientPrivateKeyFile.delete();
                if (isDeleted) {
                    log.info("文件删除成功");
                } else {
                    log.info("文件删除失败");
                }
            } else {
                log.info("文件不存在");
            }
        }

    }

    private void uploadFileToServer(VirtHostConfigPO po, ServerFile request) {
        final String id = String.valueOf(po.getId());
        final String dateTime = DateUtil.formatTime(new Date(), "yyyyMMdd");

        Path serverPublicKeyPath = Paths.get(virtHostFilePath, virtHostFileDirectory, dateTime, id, fileNames[0]);
        Path clientPublicKeyPath = Paths.get(virtHostFilePath, virtHostFileDirectory, dateTime, id, fileNames[1]);
        Path clientPrivateFile = Paths.get(virtHostFilePath, virtHostFileDirectory, dateTime, id, fileNames[2]);

        if (Objects.nonNull(request.getServerPublicKeyFile())) {
            // 上传 服务器公钥
            String serverPublicKeyFilePath = uploadPemFile(serverPublicKeyPath, request.getServerPublicKeyFile());
            po.setServerPublicKeyFile(serverPublicKeyFilePath);
        }

        if (Objects.nonNull(request.getClientPublicKeyFile())) {
            // 上传 客户端公钥
            String clientPublicKeyFilePath = uploadPemFile(clientPublicKeyPath, request.getClientPublicKeyFile());
            po.setClientPublicKeyFile(clientPublicKeyFilePath);
        }

        if (Objects.nonNull(request.getClientPrivateKeyFile())) {
            // 上传 客户端私钥
            String clientPrivateKeyFile = uploadPemFile(clientPrivateFile, request.getClientPrivateKeyFile());
            po.setClientPrivateKeyFile(clientPrivateKeyFile);
        }
    }

    private String uploadPemFile(Path path, MultipartFile uploadFile) {
        try {
            File newFile = path.toFile();
            if (newFile.isDirectory()) {
                if (!newFile.exists()) {
                    newFile.mkdirs();
                }
            } else {
                if (!newFile.getParentFile().exists()) {
                    newFile.getParentFile().mkdirs();
                }
                if (!newFile.exists()) {
                    newFile.createNewFile();
                }
            }
            // 3.将数据写入空文件中
            uploadFile.transferTo(newFile);
            return newFile.getAbsolutePath();
        } catch (Exception e) {
            log.error("写入服务器文件失败,error=>", e);
        }
        return "";
    }

    public static class ServerFile {
        // 0 --服务器公钥
        // 1-- 客户端公钥
        // 2-- 客户端私钥
        // 服务器公钥
        private MultipartFile serverPublicKeyFile;

        // 客户端公钥
        private MultipartFile clientPublicKeyFile;

        // 客户端私钥
        private MultipartFile clientPrivateKeyFile;

        public MultipartFile getServerPublicKeyFile() {
            return serverPublicKeyFile;
        }

        public void setServerPublicKeyFile(MultipartFile serverPublicKeyFile) {
            this.serverPublicKeyFile = serverPublicKeyFile;
        }

        public MultipartFile getClientPublicKeyFile() {
            return clientPublicKeyFile;
        }

        public void setClientPublicKeyFile(MultipartFile clientPublicKeyFile) {
            this.clientPublicKeyFile = clientPublicKeyFile;
        }

        public MultipartFile getClientPrivateKeyFile() {
            return clientPrivateKeyFile;
        }

        public void setClientPrivateKeyFile(MultipartFile clientPrivateKeyFile) {
            this.clientPrivateKeyFile = clientPrivateKeyFile;
        }

        public void checkServerPublicKeyFileParam() {
            String originalFilename = serverPublicKeyFile.getOriginalFilename();
            if (StringUtils.isNotBlank(originalFilename) && !originalFilename.contains(fileNames[0])) {
                BusinessException.to(EnumTypeHandleUtils.getMessage("ServerPublicKeyFile.FileFormatError"));
            }
            if (getKBSize(serverPublicKeyFile) > 50) {
                BusinessException.to(EnumTypeHandleUtils.getMessage("ServerPublicKeyFile.FileSizeError"));
            }
        }

        public void checkClientPublicKeyFileParam() {
            String originalFilename = clientPublicKeyFile.getOriginalFilename();
            if (StringUtils.isNotBlank(originalFilename) && !originalFilename.contains(fileNames[1])) {
                BusinessException.to(EnumTypeHandleUtils.getMessage("ClientPublicKeyFile.FileFormatError"));
            }
            if (getKBSize(clientPublicKeyFile) > 50) {
                BusinessException.to(EnumTypeHandleUtils.getMessage("ClientPublicKeyFile.FileSizeError"));
            }
        }

        public void checkClientPrivateKeyFileParam() {
            String originalFilename = clientPrivateKeyFile.getOriginalFilename();
            if (StringUtils.isNotBlank(originalFilename) && !originalFilename.contains(fileNames[2])) {
                BusinessException.to(EnumTypeHandleUtils.getMessage("ClientPrivateKeyFile.FileFormatError"));
            }
            if (getKBSize(clientPrivateKeyFile) > 50) {
                BusinessException.to(EnumTypeHandleUtils.getMessage("ClientPrivateKeyFile.FileSizeError"));
            }
        }

        public void checkParam() {
            checkServerPublicKeyFileParam();
            checkClientPrivateKeyFileParam();
            checkClientPublicKeyFileParam();
        }

        public static double getKBSize(MultipartFile file) {
            double fileSize = file.getSize();
            double kilobyte = (fileSize / 1024);
            return kilobyte;
        }
    }
}
