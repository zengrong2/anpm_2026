package com.wdkj.plugs.lisence.web;

import com.google.common.collect.Maps;
import com.wdkj.plugs.core.dao.LanguageConfigMapper;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IDataTableQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.lisence.service.ILisenceService;
import com.wdkj.plugs.lisence.util.Generator;
import com.wdkj.plugs.lisence.util.PropertiesSingleUtil;
import com.wdkj.plugs.model.po.EncryptEntity;
import com.wdkj.plugs.model.po.LanguageConfigPO;
import com.wdkj.plugs.model.po.LisencePo;
import com.wdkj.plugs.model.po.SysLogo;
import com.wdkj.plugs.utils.aes.AESUtil;
import com.wdkj.plugs.utils.aes.SystemUtil;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.FlowEnum;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.TypeEnum;
import com.wdkj.plugs.utils.json.JsonUtils;
import com.wdkj.plugs.utils.language.LanguageUnits;
import com.wdkj.plugs.utils.security.MD5Utils;
import com.wdkj.plugs.utils.sysparam.SystemParam;



import org.apache.commons.lang3.StringUtils;
import org.apache.tomcat.util.http.fileupload.FileUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.ObjectUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.util.WebUtils;
import org.yaml.snakeyaml.Yaml;
import com.wdkj.plugs.utils.servlet.ServletUtils;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.io.*;
import java.net.URL;
import java.net.URLEncoder;
import java.text.MessageFormat;
import java.time.LocalDateTime;
import java.util.*;


import static com.wdkj.plugs.utils.constant.BaseConstant.*;


/**
 * lisence管理
 */
@RestController
@RequestMapping("/lisence")

@CrossOrigin
public class LisenceController extends MController {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(LisenceController.class);
    @Autowired
    ConfigurableEnvironment environment;
    @Autowired
    private ILisenceService lisenceService;
    @Autowired
    private LanguageConfigMapper languageConfigMapper;

    @Value("${anpm.upload.path:/web/upgrade}")
    private String packagePath;

    @Value("${anpm.upload.size:500}")
    private Integer packageSize;

    @Value("${anpm.upload.unit:M}")
    private String packageUnit;

    @Value("${anpm.upload.check:false}")
    private boolean packageCheck;

    @Value("${anpm.upload.change:false}")
    private boolean packageChange;

    @Value("${anpm.version:}")
    private String version;
    @Value("${anpm.system-path:/web/system-logo-path}")
    private String systemLogoPath;
    @Resource
    private IDataTableQueryService dataTableQueryService;

    @PostMapping("/upload")
//    
    
    
    public Result<?> upload(HttpServletRequest request, MultipartFile files) {
        LogContent data = new LogContent();
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (null == files) {
                return new Result<>(MessageEnum.LICENSE_FILE_ERROR, localeMessage.getMessage("checkoutReport.TUFIIPRI"));
            }
            String fileName = files.getOriginalFilename();
            if (!fileName.contains(PROPERTIES)) {
                if (!fileName.contains(ZIP)) {
                    return new Result<>(MessageEnum.LICENSE_FILE_ERROR, localeMessage.getMessage("checkoutReport.TUFIIPRI"));
                }
            }
            File file = new File("");
            String abs_path = file.getAbsolutePath() + File.separator;// 获取绝对路径
            File newFile = new File(abs_path + PropertiesSingleUtil.GENERAL_CONF_FNAME);
            //通过CommonsMultipartFile的方法直接写文件（注意这个时候）
            files.transferTo(newFile);
            Properties properties = PropertiesSingleUtil.getInstance(PropertiesSingleUtil.GENERAL_CONF_FNAME);
            if (0 == properties.size()) {
                return new Result<>(MessageEnum.LICENSE_FILE_ERROR, localeMessage.getMessage("checkoutReport.TUFIIPRI"));
            }
            //验证lisence文件的是否正确
            if (!isLisence(properties)) {
                return new Result<>(MessageEnum.LICENSE_FILE_ERROR, MessageEnum.LICENSE_FILE_ERROR.lable());
            }
            //把licence信息保存到数据库
            LisencePo bean = new LisencePo();

            String content = properties.getProperty("content");
            String s = null;
            try {
                s = AESUtil.decrypt(content, AESUtil.enc_pwd);
            } catch (Exception e) {
                return new Result<>(MessageEnum.LICENSE_FILE_ERROR);
            }
            if (StringUtils.isBlank(s)) {
                return new Result<>(MessageEnum.LICENSE_FILE_ERROR);
            }
            EncryptEntity encryptEntity = JsonUtils.json2pojo(s, EncryptEntity.class);
            System.out.println((localeMessage.getMessage("lisence.CSSN") + MD5Utils.encrypt(SystemUtil.getCpuId())));
            if (!MD5Utils.encrypt(SystemUtil.getCpuId()).equals(encryptEntity.getSerialNumber())) {
                return new Result<>(MessageEnum.LICENSE_FILE_ERROR);
            }

            bean.setContent(encryptEntity.getTaskNum());
            bean.setBuyDate(encryptEntity.getBuyDate());
            bean.setEndDate(encryptEntity.getEndDate());
            bean.setSerialnumber(encryptEntity.getSerialNumber());
            bean.setUpdateTime(new Date());
            lisenceService.save(bean);
//            data.setId(bean.getId() !=null ? String.valueOf(bean.getId()) : "");
//            return new Result<>(MessageEnum.SUCCESS,data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
            return new Result<>(MessageEnum.SUCCESS);
        } catch (FileNotFoundException e) {
            logger.error("upload license is Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("checkoutReport.TUFIIPRI"));
        } catch (Exception e) {
            logger.error("upload license is Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    public File MultipartFileToFile(MultipartFile multiFile) {
        // 获取文件名
        String fileName = multiFile.getOriginalFilename();
        // 获取文件后缀
        String prefix = fileName.substring(fileName.lastIndexOf("."));
        // 若需要防止生成的临时文件重复,可以在文件名后添加随机码

        try {
            File file = File.createTempFile(fileName, prefix);
            multiFile.transferTo(file);
            return file;
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }


    public boolean isLisence(Properties properties) {
        if (!properties.containsKey(CONTENT) || properties.getProperty(CONTENT) == null) {
            return false;
        }
        return true;
    }

    @PostMapping("/get")
    
    
    public Result<?> get(HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            return lisenceService.getLisenceMap();
        } catch (Exception e) {
            logger.error("get license is Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("checkoutReport.EIPLI") + e.getMessage());
        }
    }


    @PostMapping("/getVersion")
    
    
    public Result<?> getVersion(HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            DataTable dataTable = lisenceService.querySystemParam(SystemParam.ANPM_VERSION);
            if (Objects.nonNull(dataTable) && StringUtils.isNotBlank(dataTable.getValue())) {
                version = dataTable.getValue();
            }
            Map map = Maps.newHashMap();
            map.put("version", version);
            return new Result<>(map);
        } catch (Exception e) {
            logger.error("get license is Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("lisence.EIGVN") + e.getMessage());
        }
    }

    @PostMapping("/check")
    
    
    public Result<?> check(HttpServletRequest request) {
        try {
            //todo  暂时这样
//            JSONObject data = new JSONObject();
//            data.put("addNum", 100);
//            return new Result<>(MessageEnum.SUCCESS,data);
            return lisenceService.check();
        } catch (Exception e) {
            logger.error("check license is Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("lisence.VLIE") + e.getMessage());
        }
    }

//    private void saveProperties(File file,Properties properties) throws IOException {
//        FileOutputStream fos = new FileOutputStream(file);
//        properties.store(fos,null);
//        fos.close();
//    }


    private String getSerialNumber() {
        String serialNumber = "";
        for (int i = 0; i < FIGURE_5; i++) {
            serialNumber += Generator.unique(4) + "-";
        }
        return serialNumber.substring(0, serialNumber.length() - 1);
    }


    @PostMapping("/uploadPackage")
//    
    
    
    public Result<?> uploadPackage(HttpServletRequest request, MultipartFile files) throws ServiceException {
        fileFormatCheck("zip", files);
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (null == files) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("checkoutReport.TUFIIPRI"));
            }
            fileFormatCheck2("zip", files);
            //文件大小限制
            if (!checkFileSize(files.getSize(), packageSize, packageUnit)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("checkoutReport.FSELCA") + packageSize + packageUnit + localeMessage.getMessage("checkoutReport.YCCTCFARI"));
            }

            //文件名规范的判断   以下代码暂时屏蔽  该功能仅作为上传文件用
            //(文件格式: ANPM_2.3.9.20200215.RE.zip)
//            String fileName = files.getOriginalFilename();
//            String versionName = "";
//            String[] names = fileName.split("_");
//
//            if (names == null || names.length <= 1) {
//                return new Result<>(MessageEnum.FAIL, "文件格式不正确");
//            }
//            if (!fileName.contains(".zip")) {
//                return new Result<>(MessageEnum.FAIL, "上传的文件有误，请重新上传");
//            }
//            if (StringUtils.isNotBlank(names[1])) {
//                versionName = names[1];
//            }
////            versionName = versionName.substring(0, versionName.lastIndexOf(".zip"));
//            if (packageCheck) {
//                if (version.toLowerCase().startsWith("v")) {
//                    version = version.substring(1);
//                }
//                int compareVersion = compareVersion(versionName, version);
//                if (compareVersion < 1) {
//                    return new Result<>(MessageEnum.FAIL, "安装包版本需大于当前版本");
//                }else if (compareVersion==2){
//                    return new Result<>(MessageEnum.FAIL, "文件格式不正确");
//                }
//            }
            File file = new File(packagePath);
            if (!file.exists()) {
                file.mkdirs();
            } else {

                //先删除文件
                try {
                    FileUtils.deleteDirectory(file);
                } catch (Exception e) {

                }
                //然后重新生成文件，做到覆盖已有的文件的效果
                file = new File(packagePath);
                if (!file.exists()) {
                    file.mkdirs();
                }
            }
            String fileName = files.getOriginalFilename();
            String abs_path = file.getAbsolutePath() + File.separator;// 获取绝对路径
            File newFile = new File(abs_path + File.separator + fileName);
            // TODO 上传后是否覆盖已有的文件
            //删除该文件夹下已有文件


            //通过CommonsMultipartFile的方法直接写文件
            files.transferTo(newFile);
//           修改配置文件中的版本号
//            if (packageChange) {
//                modiftYaml(versionName);
//            }
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            logger.error("upload license is Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }


    }

    public Result<?> fileFormatCheck2(String fileFormats, MultipartFile file) {
        if (!Objects.isNull(file) && !file.isEmpty()) {
            List<String> formats = Arrays.asList(fileFormats.split(","));
            String fileName = file.getOriginalFilename();
            if (fileName.indexOf(FULL_STOP) != -1) {
                String fileFormat = fileName.substring(fileName.lastIndexOf(".") + 1, fileName.length());
                if (!formats.contains(fileFormat)) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("checkoutReport.TUFIIPRI"));
                }
            } else {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("checkoutReport.TUFIIPRI"));
            }
        } else {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("checkoutReport.TUFIIPRI"));
        }
        return null;
    }

    public void modiftYaml(String version) throws IOException {
        try {
            // 读取配置
//            Resource resource = new ClassPathResource("config/application.yml");
//            File sourceFile = resource.getFile();
            URL url = LisenceController.class.getClassLoader().getResource("config/application-pro.yaml");
            if (url == null) {
                url = LisenceController.class.getClassLoader().getResource("config/application.yaml");
                if (url == null) {
                    return;
                }
            }
            String src = url.getPath();
            Yaml yaml = new Yaml();
            FileWriter fileWriter;
            FileInputStream fileInputStream = new FileInputStream(new File(src));
            Map<String, Object> yamlMap = yaml.load(fileInputStream);
            Map<String, Object> anpmMap = (Map<String, Object>) yamlMap.get("anpm");
            // 修改配置
            anpmMap.put("version", version);
            // 字符输出
            fileWriter = new FileWriter(new File(src));
            // 用yaml方法把map结构格式化为yaml文件结构
            // 重新写入yaml文件
            fileWriter.write(yaml.dumpAsMap(yamlMap));
            // 刷新
            fileWriter.flush();
            // 关闭流
            fileWriter.close();
            fileInputStream.close();
        } catch (IOException e) {
            e.printStackTrace();
            logger.error("读取application-pro.yaml失败", e.getMessage());
        }

    }

    /**
     * 判断文件大小
     *
     * @param len  文件长度
     * @param size 限制大小
     * @param unit 限制单位（B,K,M,G）
     * @return
     */
    public static boolean checkFileSize(Long len, int size, String unit) {
        double fileSize = 0;
        if (FlowEnum.lable(FIGURE_0).equals(unit.toUpperCase())) {
            fileSize = (double) len;
        } else if (FlowEnum.lable(FIGURE_1).equals(unit.toUpperCase())) {
            fileSize = (double) len / 1024;
        } else if (FlowEnum.lable(FIGURE_2).equals(unit.toUpperCase())) {
            fileSize = (double) len / 1048576;
        } else if (FlowEnum.lable(FIGURE_3).equals(unit.toUpperCase())) {
            fileSize = (double) len / 1073741824;
        }
        if (fileSize > size) {
            return false;
        }
        return true;
    }


    /**
     * 版本号比较
     *
     * @param v1
     * @param v2
     * @return 0代表相等，1代表左边大，-1代表右边大，2文件格式错误
     * Utils.compareVersion("1.0.358_20180820090554","1.0.358_20180820090553")=1
     */
    public static int compareVersion(String v1, String v2) {
        try {
            if (v1.equals(v2)) {
                return 0;
            }
            String[] version1Array = v1.split("[._]");
            String[] version2Array = v2.split("[._]");
            int index = 0;
            int minLen = Math.min(version1Array.length, version2Array.length);
            long diff = 0;

            while (index < minLen
                    && (diff = Long.parseLong(version1Array[index])
                    - Long.parseLong(version2Array[index])) == 0) {
                index++;
            }
            if (diff == 0) {
                for (int i = index; i < version1Array.length; i++) {
                    if (Long.parseLong(version1Array[i]) > 0) {
                        return 1;
                    }
                }

                for (int i = index; i < version2Array.length; i++) {
                    if (Long.parseLong(version2Array[i]) > 0) {
                        return -1;
                    }
                }
                return 0;
            } else {
                return diff > 0 ? 1 : -1;
            }

        } catch (Exception e) {
            //2 表示错误
            return 2;
        }
    }



    @PostMapping("/sysLogoUpdate")
    
    public Result<?> imgFile(SysLogo sysLogo, HttpServletRequest request) {
        try {
            Integer deleteState = sysLogo.getDelete();
            if(Objects.nonNull(deleteState) && TypeEnum.TYPE1.code() == deleteState){
                return deleteLogo(sysLogo);
            }
            String result = checkSysLogo(sysLogo);
            if (StringUtils.isNotEmpty(result)) {
                return new Result<>(MessageEnum.FAIL, result);
            }
            MultipartFile file = null;
            boolean isMultipart = ServletUtils.isMultipartRequest(request);
            if (isMultipart) {
                MultipartHttpServletRequest multipartRequest = ServletUtils.getMultipartRequest(request);
                file = multipartRequest.getFile("file");
//                if (file == null) {
//                    return new Result<>(MessageEnum.FAIL, "请上传文件");
//                }
            }
//            else {
//                return new Result<>(MessageEnum.FAIL, "请上传文件");
//            }


            if (file != null) {

                fileFormatCheck("png,PNG", file);

                if (file.getSize() > FIGURE_1 * FIGURE_1024 * FIGURE_1024) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("lisence.FileSizeExceeds"));
                }
            }

//            if (file.isEmpty()) {
//                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_FILE.lable());
//            }

//            String fileName = file.getOriginalFilename();
            //本地测试
//            String pathname = "C:\\Users\\Administrator\\AppData\\Local\\Temp\\tomcat.2021.1770178928826090036\\work\\Tomcat\\localhost\\ROOT" + getUploadPath(systemLogoPath, fileName);
//            String pathname = getUploadPath(systemLogoPath, fileName);
//            File dest = new File(pathname);
//            if (!dest.exists()) {
//                dest.mkdirs();
//            }
//            file.transferTo(dest);
//            sysLogo.setPath(pathname);
            System.out.println("*************************sysLogoUpdate**************************");
//            System.out.println(pathname);
            System.out.println("*************************sysLogoUpdate**************************");
            if (sysLogo != null) {
                if (file != null) {
                    byte[] bytes = null;
                    try {
                        bytes = file.getBytes();
                    } catch (Exception e) {
                        throw new RuntimeException(localeMessage.getMessage("lisence.TRFIIE"));
                    }
                    sysLogo.setImage(bytes);
                    sysLogo.setPath(file.getOriginalFilename());
                }

                // 封装国际化切换实体
                LanguageConfigPO languageConfigPO = new LanguageConfigPO();
                Integer language = LanguageUnits.getDefaultLocaleEnum().getCode();
                languageConfigPO.setLanguage(language);
                languageConfigPO.setValue(sysLogo.getName());
                languageConfigPO.setCreateTime(LocalDateTime.now());
                if (Objects.isNull(sysLogo.getId())) {
                    lisenceService.saveLogo(sysLogo);
                    // 保存国际化切换
//                    languageConfigPO.setKey(key + "");
//                    languageConfigMapper.insert(languageConfigPO);
                } else {
                    lisenceService.updateLogo(sysLogo);
                    // 修改国际化切换
                    languageConfigPO.setKey(sysLogo.getId() + "");
                    if (ObjectUtils.isEmpty(languageConfigMapper.selectByLanguageKey(sysLogo.getId() + "", language))) {
                        languageConfigMapper.insert(languageConfigPO);
                    } else {
                        languageConfigMapper.updateByPrimaryKey(languageConfigPO);
                    }
                }
            }
            return new Result<>(MessageEnum.SUCCESS, new LogContent(sysLogo.getName()), EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("sysLogoUpdate Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    private Result<?> deleteLogo(SysLogo sysLogo) {
        Integer id = sysLogo.getId();
        if (Objects.nonNull(id)) {
            lisenceService.deleteLogoById(id);
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    private String checkSysLogo(SysLogo sysLogo) {
        //系统名称
        String name = CheckParamsUtils.checkString(sysLogo.getName(), localeMessage.getMessage("lisence.systemName"), 200);
        if (StringUtils.isNotEmpty(name)) {
            return name;
        }
        //版本信息
        if (StringUtils.isEmpty(sysLogo.getCopyright())) {
            return localeMessage.getMessage("lisence.PECI");
        }
        if (sysLogo.getCopyright().length() > FIGURE_200) {
            return localeMessage.getMessage("lisence.PECCI");
        }
        return "";
    }

    private String getUploadPath(String path, String fileName) {
        if (StringUtils.isBlank(path)) {
            throw new RuntimeException(localeMessage.getMessage("lisence.TTPCBE"));
        }
        if (StringUtils.isNotBlank(fileName)) {
            String[] uuids = UUID.randomUUID().toString().split("-");
            String uuid = uuids[uuids.length - 1];
            fileName = DateUtil.getDayTime(new Date()) + "_" + uuid + "_" + fileName;
        }

        return path + File.separator + fileName;
    }

    @PostMapping("/queryLogo")
    
    
    public Result<?> queryLogo(String isFirst) {
        try {
            SysLogo sysLogo = lisenceService.queryLogo(isFirst);
//            如果syslogo中  没有 图片文件  那就把path置null
            if (sysLogo != null) {
                if (Objects.nonNull(sysLogo.getImage())) {
                    sysLogo.setPath(MessageFormat.format(IMAGE_URL, sysLogo.getId()));
                } else {
                    sysLogo.setPath(null);
                }
            }
            return new Result<>(sysLogo);
        } catch (Exception e) {
            logger.error("queryLogo is Error", e);
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("lisence.EIOSL") + e.getMessage());
        }
    }

    /***
     * 查询界面引导是否显示
     */
    @GetMapping("/queryInterfaceGuidance")
    public Result<?> queryInterfaceGuidance(HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        return lisenceService.queryInterfaceGuidance(user);
    }

    public static final String IMAGE_URL = "/lisence/wifi-report/image/download";

    @GetMapping("/wifi-report/image/download")
    
    public ResponseEntity<byte[]> appearPictureDownload() {
        try {
            SysLogo sysLogo = lisenceService.queryLogo(0);
            if (Objects.isNull(sysLogo)) {
                throw new RuntimeException(MessageEnum.NO_FILE.lable());
            }
            String filename = sysLogo.getPath();
            //创建http头信息的对象
            HttpHeaders header = new HttpHeaders();
            // 标记以流的方式做出响应
            header.setContentType(MediaType.APPLICATION_OCTET_STREAM);
            //设置以弹窗的方式提示用户下载
            //attachment 表示以附件的形式响应给客户端
            header.setContentDispositionFormData("attachment", URLEncoder.encode(filename, "utf-8"));
            return new ResponseEntity(sysLogo.getImage(), header, HttpStatus.CREATED);
        } catch (Exception e) {
            logger.error("appearPictureDownload - error : 文件下载失败", e);
            throw new RuntimeException(localeMessage.getMessage("lisence.FileDownload"));
        }
    }
}
