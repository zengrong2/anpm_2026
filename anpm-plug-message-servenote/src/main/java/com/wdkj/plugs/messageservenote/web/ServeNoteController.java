package com.wdkj.plugs.messageservenote.web;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.alibaba.fastjson.JSON;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.ISecretKeyService;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.groups.UpdateGroups;
import com.wdkj.plugs.groups.ValidationOrder;
import com.wdkj.plugs.messageservenote.service.IServeNoteService;
import com.wdkj.plugs.model.po.ServeMail;
import com.wdkj.plugs.model.po.ServeNote;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.json.JsonUtils;
import com.wdkj.plugs.utils.string.StringUtils;


import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.ResourceUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;


import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.*;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;


/**
 * @ClassName ServeNoteController
 * @Description TODO
 * @Author Mr.zmh
 * @Date 2021/7/22 15:10
 */
@RestController
@RequestMapping("/serveNote")

public class ServeNoteController extends MController {
	@Autowired
	private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(ServeNoteController.class);

    @Autowired
    private IServeNoteService serveNoteService;
    @Resource
    private RestTemplate restTemplate;
    @Autowired
    public IOrgQueryService orgQueryService;
    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;

    @Value("${anpm.service.msgserverip:10.0.0.99}")
    private String msgserverip;
    @Value("${anpm.service.msgserverport:2011}")
    private String msgserverport;
    public static final String ADDRESS_1 = "0:0:0:0:0:0:0:1";
    public static final String ADDRESS_2 = "127.0.0.1";

    @Autowired
    private ISecretKeyService secretKeyService;
    @PostMapping("/readSdk")
    
    public Result<?> readSdk(HttpServletResponse response, MultipartFile file) {
        Boolean isloc = this.selectIp();
        if (file == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.NO_FILE.lable());
        }
        // 获取文件名
        String fileNames = file.getOriginalFilename();
        if (fileNames.indexOf(SLASH) != -1) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServenote.PDNUTSSITFN"));
        }
        // 获取文件的后缀名
        String fileName = fileNames.substring(0, fileNames.lastIndexOf(".")) + "_" + System.currentTimeMillis();
        System.out.println(localeMessage.getMessage("messageServenote.TUFIN") + fileName);
        String suffixName = fileNames.substring(fileNames.lastIndexOf("."));
        System.out.println(localeMessage.getMessage("messageServenote.TheUploadedSuffix") + suffixName);
        // 文件上传后的路径
        String filePath = "";
        if (isloc) {
            filePath = System.getProperty("user.dir") + "/anpm-plug-server/src/main/resources/noteSdks/";
        } else {
            filePath = System.getProperty("user.dir") + "/noteSdks/";
        }
        File dest = new File(filePath + fileName + suffixName);
        System.out.println("dest：" + dest);
        // 检测是否存在目录
        if (!dest.getParentFile().exists()) {
            dest.getParentFile().mkdirs();
        }
        try {
            file.transferTo(dest);
            return new Result<>(MessageEnum.SUCCESS);
        } catch (IllegalStateException e) {
            e.printStackTrace();
        } catch (IOException e) {
            e.printStackTrace();
        }
        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServenote.uploadFailed"));
    }

    /**
     * page
     */
    @PostMapping("/getPage")
    
    public Result<?> getPage(HttpServletRequest request, Integer pageNo, Integer pageSize, Integer orgId, String datas) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
//                } else if (Role.AUTH_PERM_ORG == roleRange) {
//                    orgIds = new ArrayList<>();
//                    orgIds.add(user.getOrgId());
                } else {
                    creatorId = user.getId();
                }
            }
            if (orgId != null) {
                orgIds = orgQueryService.findChildrenOrgAndDepartById(orgId, user);
            }
            PageList<ServeNote> serveNote = serveNoteService.getPage(orgIds, creatorId, datas, orgId, pageNo, pageSize);

            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(serveNote, new ArrayList<>(serveNote), pageSize));
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 新增或者更新
     *
     * @param
     */
    @PostMapping("/save")
    
    public Result<?> saveOrUpdate(HttpServletRequest request, @Validated({ValidationOrder.class}) @ModelAttribute ServeNote note, MultipartFile file) throws ServiceException {

        if(!StringUtils.isEmpty(note.getName())){
            Boolean aBoolean = CheckUtil.checkName(note.getName());
            if (!aBoolean){
                return new Result<>(MessageEnum.FAIL,localeMessage.getMessage("messageServenote.PETCSSN"));
            }
        }

        ResultCk ckUrl=CheckUtil.checkUrl(note.getUrl());
        if(!ckUrl.isSuccess()) {

        	return new Result<>(MessageEnum.FAIL,localeMessage.getMessage("messageServenote.PETCU"));
        }
        //校验url参数
        boolean flag = validatedUrlPara(note.getUrlPara());
        if (!flag){
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServenote.PECUP"));
        }

        if (!StringUtils.isEmpty(note.getTestPhon())){
            String testPhone = secretKeyService.getRealValueByWeb(note.getTestPhon());
            Boolean phone = CheckUtil.checkEasyPhone(testPhone);
            if (!phone){
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServenote.PEAVPN"));
            }
        }

        Integer topoId = 0;
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        String fileName = null;
        note.setTestPhon(secretKeyService.getRealValueByWeb(note.getTestPhon()));
        //文件上传保存
        if (file != null) {
            Boolean isloc = this.selectIp();
            // 获取文件名
            String fileNames = file.getOriginalFilename();
            if (fileNames.indexOf(SLASH) != -1) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServenote.PDNUTSSITFN"));
            }
            // 获取文件的后缀名
            fileName = fileNames.substring(0, fileNames.lastIndexOf(".")) + "_" + System.currentTimeMillis() + fileNames.substring(fileNames.lastIndexOf("."));
            System.out.println(localeMessage.getMessage("messageServenote.TUFIN") + fileName);
            // 文件上传后的路径
            String filePath = "";
            if (isloc) {
                filePath = System.getProperty("user.dir") + "/anpm-plug-server/src/main/resources/noteSdks/";
            } else {
                filePath = System.getProperty("user.dir") + "/noteSdks/";
            }
            File dest = new File(filePath + fileName);
            System.out.println("dest：" + dest);
            // 检测是否存在目录
            if (!dest.getParentFile().exists()) {
                dest.getParentFile().mkdirs();
            }
            try {
                file.transferTo(dest);
//                return new Result<>(MessageEnum.SUCCESS);
            } catch (IllegalStateException e) {
                e.printStackTrace();
            } catch (IOException e) {
                e.printStackTrace();
            }
//            return new Result<>(MessageEnum.FAIL,"上传失败");
        }
        LogContent data = new LogContent();
        if (user.getId() != null) note.setCreatorId(user.getId());
        try {
            Org org = orgQueryService.findOrgById(note.getOrgId());
            if (org == null){
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServenote.PETCOI"));
            }
            if (note.getName() != null && (!"".equals(note.getName()))) {
                List<ServeNote> notes = serveNoteService.getNotesByName(note.getName(), note.getOrgId());
                if (note.getId() == null && notes.size() > 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServenote.TSSSAE"));
                }
                if (note.getId() != null) {
                    for (ServeNote m : notes) {
                        if (m.getName() != null && (!m.getId().equals(note.getId()))) {
                            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServenote.TSSSAE"));
                        }
                    }
                }
            }
            if (note.getId() == null) {
                //新增时判断该用户所在机构是否已存在短信服务
                List<ServeMail> m = serveNoteService.getByOrg(note.getOrgId());
                if (m.size() > 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServenote.SSAEITO"));
                }
            } else {
                //修改时判断该邮件服务是否存在
                String[] ids = {note.getId() + ""};
                Integer m = serveNoteService.getByIds(ids);
                if (m == 0) {
                    return new Result<>(MessageEnum.IS_NOT_EXIST, localeMessage.getMessage("messageServemail.TSDCIDPTA"));
                }
            }
            if (fileName != null) {
                note.setSdkFile(fileName);
            }

            topoId = serveNoteService.saveOrUpdate(note);
            data.setId(topoId !=null ? String.valueOf(topoId) : "");
            data.setName(note.getName());
            return new Result<>(MessageEnum.SUCCESS, data,EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }

    }

    /**
     * 校验url参数正确性
     * @param urlPara
     * @return
     */
    private boolean validatedUrlPara(String urlPara) {

        AtomicBoolean flag = new AtomicBoolean(true);
        boolean json2 = JsonUtils.isJSON2(urlPara);
        if (json2){
              //正确格式
            Map<String,String> map = (Map<String, String>) JSON.parse(urlPara);

            //校验value
            int count = 0;
            Set<Map.Entry<String, String>> entries = map.entrySet();
            for (Map.Entry<String, String> entry : entries) {
                String value = entry.getValue();
                if ("${content}".equals(value) || "${mobile}".equals(value)){
                   count ++;
                }
            }

            if (count != FIGURE_2){
                flag.set(false);
            }

            map.forEach((k,v) ->{
//                boolean key = k.matches(BaseConstant.CHAIN_NUMBER_ENGLISH);
                if(k.length() > FIGURE_50 ||v.length() > FIGURE_50){
                    flag.set(false);
                    return;
                }
//                boolean value = v.matches(BaseConstant.SPECIAL_CHARACTER);
//                if (!value){
//                    //不符合${value}格式
//                    flag.set(false);
//                    return;
//                }
                //格式正确的数据
//                String result = v.substring(2,v.length() - 1);
//                boolean value1 = result.matches(BaseConstant.CHAIN_NUMBER_ENGLISH);
//                if (!value1 || result.length() > 50){
//                    flag.set(false);
//                    return;
//                }
            });

        }else {
            return flag.get();
        }

        return flag.get();
    }

    /**
     * 新增或者更新
     *
     * @param
     */
    @PostMapping("/update")
    
    public Result<?> update(HttpServletRequest request, @Validated({ValidationOrder.class, UpdateGroups.class}) @ModelAttribute ServeNote note, MultipartFile file) throws ServiceException {

    	ResultCk ckUrl=CheckUtil.checkUrl(note.getUrl());
        if(!ckUrl.isSuccess()) {
        	return new Result<>(MessageEnum.FAIL,localeMessage.getMessage("messageServenote.PETCU"));
        }

        boolean flag = validatedUrlPara(note.getUrlPara());
        if (!flag){
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServenote.PECUP"));
        }

        if (!StringUtils.isEmpty(note.getTestPhon())){
            String testPho = secretKeyService.getRealValueByWeb(note.getTestPhon());
            Boolean phone = CheckUtil.validatedPhone(testPho);
            if (!phone){
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServenote.PEAVPN"));
            }
        }

        if(!StringUtils.isEmpty(note.getName())){
            Boolean aBoolean = CheckUtil.checkName(note.getName());
            if (!aBoolean){
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServenote.PETCSSN"));
            }
        }

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        String fileName = null;
        note.setTestPhon(secretKeyService.getRealValueByWeb(note.getTestPhon()));
        //文件上传保存
        if (file != null) {
            Boolean isloc = this.selectIp();
            // 获取文件名
            String fileNames = file.getOriginalFilename();
            if (fileNames.indexOf(SLASH) != -1) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServenote.PDNUTSSITFN"));
            }
            // 获取文件的后缀名
            fileName = fileNames.substring(0, fileNames.lastIndexOf(".")) + "_" + System.currentTimeMillis() + fileNames.substring(fileNames.lastIndexOf("."));
            System.out.println(localeMessage.getMessage("messageServenote.TUFIN") + fileName);
            // 文件上传后的路径
            String filePath = "";
            if (isloc) {
                filePath = System.getProperty("user.dir") + "/anpm-plug-server/src/main/resources/noteSdks/";
            } else {
                filePath = System.getProperty("user.dir") + "/noteSdks/";
            }
            File dest = new File(filePath + fileName);
            System.out.println("dest：" + dest);
            // 检测是否存在目录
            if (!dest.getParentFile().exists()) {
                dest.getParentFile().mkdirs();
            }
            try {
                file.transferTo(dest);
//                return new Result<>(MessageEnum.SUCCESS);
            } catch (IllegalStateException e) {
                e.printStackTrace();
            } catch (IOException e) {
                e.printStackTrace();
            }
//            return new Result<>(MessageEnum.FAIL,"上传失败");

        }
        LogContent data = new LogContent();
        if (user.getId() != null) note.setCreatorId(user.getId());
        try {
            Org org = orgQueryService.findOrgById(note.getOrgId());
            if (org == null){
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServenote.PETCOI"));
            }
            if (note.getName() != null && (!"".equals(note.getName()))) {
                List<ServeNote> notes = serveNoteService.getNotesByName(note.getName(), note.getOrgId());
                if (note.getId() == null && notes.size() > 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServenote.TSSSAE"));
                }
                if (note.getId() != null) {
                    for (ServeNote m : notes) {
                        if (m.getName() != null && (!m.getId().equals(note.getId()))) {
                            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServenote.TSSSAE"));
                        }
                    }
                }
            }
            if (note.getId() == null) {
                //新增时判断该用户所在机构是否已存在短信服务
                List<ServeMail> m = serveNoteService.getByOrg(note.getOrgId());
                if (m.size() > 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServenote.SSAEITO"));
                }
            } else {
                //修改时判断该邮件服务是否存在
                String[] ids = {note.getId() + ""};
                Integer m = serveNoteService.getByIds(ids);
                if (m == 0) {
                    return new Result<>(MessageEnum.IS_NOT_EXIST, localeMessage.getMessage("messageServemail.TSDCIDPTA"));
                }
            }
            if (fileName != null) {
                note.setSdkFile(fileName);
            }

            serveNoteService.saveOrUpdate(note);
            data.setId(note.getId() !=null ? String.valueOf(note.getId()) : "");
            data.setName(note.getName());
            return new Result<>(MessageEnum.SUCCESS, data,EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }

    }
    /**
     * 模板文件下载
     *
     * @return
     */
    @PostMapping("/download")
    
    public OutputStream download(HttpServletRequest request, HttpServletResponse response, String fileName) throws IOException {
        User user = Context.getCurrentUser(request);
        if (user == null) throw new ParamException(MessageEnum.LOGIN_NO.lable());
        if (fileName != null) {
            Boolean isloc = this.selectIp();
            // 文件上传后的路径
            String filePath = "";
            if (isloc) {
                filePath = System.getProperty("user.dir") + "/anpm-plug-server/src/main/resources/noteSdks/";
            } else {
                filePath = System.getProperty("user.dir") + "/noteSdks/";
            }
            File file = ResourceUtils.getFile(filePath + fileName);
            //设置文件路径
//                File file = new File(memberFile.getPath());
            if (file.exists()) {
                byte[] buffer = new byte[1024];
                FileInputStream fis = null;
                BufferedInputStream bis = null;
                try {
                    fis = new FileInputStream(file);
                    bis = new BufferedInputStream(fis);
                    OutputStream os = response.getOutputStream();
                    int i = bis.read(buffer);
                    while (i != -1) {

                        os.write(buffer, 0, i);
                        i = bis.read(buffer);
                    }
                    return os;
                } catch (Exception e) {
                    e.printStackTrace();
                    logger.error("下载失败");
                } finally {
                    if (bis != null) {
                        try {
                            bis.close();
                        } catch (IOException e) {
                            e.printStackTrace();
                        }
                    }
                    if (fis != null) {
                        try {
                            fis.close();
                        } catch (IOException e) {
                            e.printStackTrace();
                        }
                    }
                }
            }
        }
        return null;
    }

    @PostMapping("/testNote")
    
    public Result<?> testNote(ServeNote note) {
        try {
            MultiValueMap<String, Object> paramMap = new LinkedMultiValueMap<String, Object>();
            paramMap.add("url", note.getUrl());
            paramMap.add("urlPara", note.getUrlPara());
            paramMap.add("script", note.getScript());
            paramMap.add("name", note.getName());
            paramMap.add("orgId", note.getOrgId());
            paramMap.add("serverIp", note.getServerIp());
            paramMap.add("serverProt", note.getServerProt());
            paramMap.add("noteUser", note.getNoteUser());
            paramMap.add("notePwd", note.getNotePwd());
            paramMap.add("sdkFile", note.getSdkFile());
            paramMap.add("testPhon", secretKeyService.getRealValueByWeb(note.getTestPhon()));
            paramMap.add("testContent", note.getTestContent());
            paramMap.add("creatorId", note.getCreatorId());
            String url = "http://" + msgserverip + ":" + msgserverport + "/message/testNote";
            ResponseEntity<Result> entity = restTemplate.postForEntity(url, paramMap, Result.class);
            logger.error("测试发送短信 --> {} ", entity);
            logger.error("测试发送短信 --> ", entity);
            Result result = new Result<>();
            if (entity != null) {
                result.setData(entity.getBody().getData());
                result.setCode(entity.getBody().getCode());
                result.setMsg(entity.getBody().getMsg());
            } else {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServenote.RKDIE"));
            }
            return result;
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("测试发送邮箱失败={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 删除
     *
     * @param
     */
    @PostMapping("/delete")
    
    public Result<?> delete(HttpServletRequest request, String ids) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        LogContent data = new LogContent();
        try {
            ResultCk resultCk = CheckUtil.checkIds(ids);
            if (!resultCk.isSuccess()){
                return new Result<>(MessageEnum.FAIL,resultCk.getMsg());
            }
            data.setId(ids);
            data.setName(sysAuditLogQueryService.queryNameByIdsArr("message_serve_note","name","id",ids));
            String[] idss = ids.split(",");
            Integer ent = serveNoteService.getByIds(idss);
            if (ent != idss.length) return new Result<>(MessageEnum.IS_NOT_EXIST, MessageEnum.DATA_NULL_AGAIN.lable());
            serveNoteService.delete(idss);
            return new Result<>(MessageEnum.SUCCESS,data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }

    }

    public Boolean selectIp() {
        String ipHostAddress = "";
        try {
            Enumeration<NetworkInterface> allNetInterfaces = NetworkInterface.getNetworkInterfaces();
            while (allNetInterfaces.hasMoreElements()) {
                NetworkInterface netInterface = (NetworkInterface) allNetInterfaces.nextElement();
                Enumeration<InetAddress> addresses = netInterface.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress ip = (InetAddress) addresses.nextElement();
                    if (ip instanceof Inet4Address
                            && !ip.isLoopbackAddress() //loopback地址即本机地址，IPv4的loopback范围是127.0.0.0 ~ 127.255.255.255
                            && !ip.getHostAddress().contains(":")) {
                        logger.info("本机的IP = " + ip.getHostAddress());
                        ipHostAddress = ip.getHostAddress();
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        if (ADDRESS_1.equals(ipHostAddress) || ADDRESS_2.equals(ipHostAddress)) {
            return true;
        }

        byte[] addr = IpVerify.textToNumericFormatV4(ipHostAddress);
//        byte[] addr = IPAddressUtil.textToNumericFormatV4(ipHostAddress);
        final byte b0 = addr[0];
        final byte b1 = addr[1];
        //10.x.x.x/8
        final byte SECTION_1 = 0x0A;
        //172.16.x.x/12
        final byte SECTION_2 = (byte) 0xAC;
        final byte SECTION_3 = (byte) 0x10;
        final byte SECTION_4 = (byte) 0x1F;
        //192.168.x.x/16
        final byte SECTION_5 = (byte) 0xC0;
        final byte SECTION_6 = (byte) 0xA8;
        switch (b0) {
            case SECTION_1:
                return true;
            case SECTION_2:
                if (b1 >= SECTION_3 && b1 <= SECTION_4) {
                    return true;
                }
            case SECTION_5:
                switch (b1) {
                    case SECTION_6:
                        return true;
                    default:
                }
            default:
                return false;
        }
    }

    public void excelFile(HttpServletResponse response, List<String> title, List<List<Object>> list, String filename) throws IOException {
        OutputStream os = null;
        InputStream is = null;
        try {
            os = response.getOutputStream();
            response.setContentType("application/vnd.ms-excel;charset=UTF-8");
            response.setHeader("Content-disposition", "attachment;filename=specialData.xlsx");
            File file = null;
            try {
                file = ResourceUtils.getFile(ResourceUtils.CLASSPATH_URL_PREFIX + "noteSdks/" + filename);
            } catch (Exception e) {
                logger.error("GetResource[ClassPathResource] specialData.xlsx  Error={}", e.getMessage());
            }
            if (file == null) {
                String path = System.getProperty("user.dir") + File.separator + "noteSdks/" + filename;
                file = new File(path);
            }
            is = new FileInputStream(file);
            byte[] buffer = new byte[is.available()];
            is.read(buffer);
            is.close();
            // 清空response
            response.reset();
            // 设置response的Header
            response.addHeader("Content-Disposition", "attachment;filename=" + new String(filename.getBytes()));
            response.addHeader("Content-Length", "" + file.length());
            OutputStream toClient = new BufferedOutputStream(response.getOutputStream());
            response.setContentType("application/octet-stream");
            toClient.write(buffer);
            toClient.flush();
            toClient.close();
        } catch (IOException e) {
            logger.error("excelFile error:{}", e.getMessage());
        } finally {
            if (os != null) {
                os.close();
            }
            if (is != null) {
                is.close();
            }
        }
    }

    public static void main(String[] args) {
    	String matchString = "htt://124";
    	 String pattern = "(http|https):\\/\\/([\\w.]+\\/?)\\S*";
    	 System.out.println(Pattern.matches(pattern, matchString));
    	 System.out.println(CheckUtil.checkUrl(matchString).isSuccess());
	}
}
