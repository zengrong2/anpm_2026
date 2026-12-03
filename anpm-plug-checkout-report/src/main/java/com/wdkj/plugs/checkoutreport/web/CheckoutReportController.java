package com.wdkj.plugs.checkoutreport.web;

import com.wdkj.plugs.core.i18n.LocaleMessage;

import cn.hutool.core.io.resource.ClassPathResource;
import cn.hutool.core.map.MapUtil;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.jcraft.jsch.Session;
import com.wdkj.plugs.checkoutreport.service.ICheckoutReportService;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.constant.DiagnosisConstant;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.groups.DefaultGroups;
import com.wdkj.plugs.groups.ValidationOrder;
import com.wdkj.plugs.model.bo.CheckoutReportQuery;
import com.wdkj.plugs.model.bo.QualityReportQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.CheckoutReportVo;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.enu.FlowEnum;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.excel.ExcelUtils;




import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.tomcat.util.http.fileupload.FileUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.ResourceUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.*;
import java.net.URLEncoder;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * @author xiewenjie
 * @date 2022/5/25
 */
@RestController
@RequestMapping("/checkoutreport")

public class CheckoutReportController extends MController {
	@Autowired
	private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(CheckoutReportController.class);
    @Autowired
    private ICheckoutReportService checkoutReportService;
    @Autowired
    public IOrgQueryService orgQueryService;

    @Value("${anpm.upload.report.template.size:50}")
    private Integer packageSize;

    @Value("${anpm.upload.report.template.unit:M}")
    private String packageUnit;

    /*@Value("${anpm.upload.report.pptxTemplate.path:/web/uploadFile/report/pptxTemplate}")
    private String reportPptxTemplatePath;

    @Value("${anpm.upload.report.docxTemplate.path:/web/uploadFile/report/docxTemplate}")
    private String reportDocxTemplatePath;*/
    @Value("${server.report.template-path}")
    private String reportPptxTemplatePath;

    @Value("${server.report.template-path}")
    private String reportDocxTemplatePath;

    /*@Value("${anpm.upload.report.generate.path:/web/uploadFile/report/generate}")
    private String reportGeneratePath;*/

    @Value("${server.report.target-path}")
    private String reportGeneratePath;

    /**
     * 列表查询
     *
     * @param request
     * @return
     */
    @PostMapping("/list")
      public Result<?> list(@RequestBody CheckoutReportQuery checkoutReportQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            Integer orgId = checkoutReportQuery.getOrgId();
            if (orgId != null){
                checkoutReportQuery.setOrgIdList(orgQueryService.findChildrenOrgAndDepartById(orgId, user));
            }else{
                if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                    int roleRange = user.getRoleRange().intValue();
                    if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                        checkoutReportQuery.setOrgIdList(user.getOrg().getChildrenIds());
                    } else if (Role.AUTH_PERM_SELF == roleRange) {
                        checkoutReportQuery.setUserId(user.getId());
                    }
                }
            }
            PageList<CheckoutReportVo> list = checkoutReportService.getPageList(user,checkoutReportQuery,checkoutReportQuery.getPageNo(), checkoutReportQuery.getPageSize());
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), checkoutReportQuery.getPageSize()));
        } catch (Exception e) {
            logger.error("Query qualityReportQuery List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/insert")
    
    public Result<?> insert(CheckoutReport checkoutReport,HttpServletRequest request) {
        try {

            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<Integer> orgIds = new ArrayList<>();
            checkoutReport.setCreatorId(user.getId());
            /*Result<?> result = checkoutReportService.checkParam(checkoutReport);
            if (result.getCode() != MessageEnum.SUCCESS.code()){
                return result;
            }*/
            if (checkoutReport.getOrgId() != null) {
                orgIds = orgQueryService.findChildrenOrgAndDepartById(checkoutReport.getOrgId(), user);
            }
            return checkoutReportService.insert(request,checkoutReport,orgIds);
        } catch (Exception e) {
            logger.error("insert  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }
    }

    @PostMapping("/delete")
    
    public Result<?> delete(String ids, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(StringUtils.isEmpty(ids)){
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.PICBE"));
            }
            List<Integer> idList= ListUtils.StringToList(ids);
            for (Integer id : idList) {
                Map<String, Object> map = checkoutReportService.queryDataById(id);
                if (MapUtil.isEmpty(map)){
                    return new Result<>(MessageEnum.DATA_IS_DELETE, MessageEnum.DATA_IS_DELETE.lable());
                }
            }

            return checkoutReportService.delete(ids, user);
        } catch (Exception e) {
            logger.error(" delete  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/uploadPptxFile")
    
    
    public Result<?> uploadPptxFile(HttpServletRequest request, MultipartFile files) throws ServiceException {
        fileFormatCheck("pptx",files);
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(null == files){
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("checkoutReport.TUFIIPRI"));
            }
            fileFormatCheck2("pptx",files);
            //文件大小限制
            if (!checkFileSize(files.getSize(), packageSize, packageUnit)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("checkoutReport.FSELCA") + packageSize + packageUnit + localeMessage.getMessage("checkoutReport.YCCTCFARI"));
            }
            File file = new File(reportPptxTemplatePath);
            if (!file.exists()) {
                file.mkdirs();
            } else {
                // 获取目录中的所有文件和子目录
                File[] pptxFiles = file.listFiles();
                // 判断目录是否为空或不存在
                if (pptxFiles != null && pptxFiles.length > 0) {
                    for (File pptxFile : pptxFiles) {
                        if (pptxFile.isFile() && pptxFile.getName().endsWith(".pptx")) {  // 检查文件扩展名是否为.pptx
                            //先删除文件
                            try {
                                FileUtils.forceDelete(pptxFile);
                            } catch (Exception e) {

                            }
                        }
                    }
                }
                //然后重新生成文件，做到覆盖已有的文件的效果
                file = new File(reportPptxTemplatePath);
                if (!file.exists()) {
                    file.mkdirs();
                }
            }
            String fileName = files.getOriginalFilename();
            String abs_path = file.getAbsolutePath() + File.separator;// 获取绝对路径
            File newFile = new File(abs_path + File.separator + fileName);
            // TODO 上传后是否覆盖已有的文件
            //通过CommonsMultipartFile的方法直接写文件
            files.transferTo(newFile);
            LogContent data = new LogContent();
            data.setId("");
            data.setName(fileName);
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
            /*return new Result<>(MessageEnum.SUCCESS);*/
        } catch (Exception e) {
            logger.error("upload license is Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    @PostMapping("/uploadDocxFile")
    
    
    public Result<?> uploadDocxFile(HttpServletRequest request, MultipartFile files) throws ServiceException {
        fileFormatCheck("docx",files);
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(null == files){
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("checkoutReport.TUFIIPRI"));
            }
            fileFormatCheck2("docx",files);
            //文件大小限制
            if (!checkFileSize(files.getSize(), packageSize, packageUnit)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("checkoutReport.FSELCA") + packageSize + packageUnit + localeMessage.getMessage("checkoutReport.YCCTCFARI"));
            }
            File file = new File(reportDocxTemplatePath);
            if (!file.exists()) {
                file.mkdirs();
            } else {
                // 获取目录中的所有文件和子目录
                File[] docxFiles = file.listFiles();
                // 判断目录是否为空或不存在
                if (docxFiles != null && docxFiles.length > 0) {
                    for (File docxFile : docxFiles) {
                        if (docxFile.isFile() && docxFile.getName().endsWith(".docx")) {  // 检查文件扩展名是否为.pptx
                            //先删除文件
                            try {
                                FileUtils.forceDelete(docxFile);
                            } catch (Exception e) {

                            }
                        }
                    }
                }
                //然后重新生成文件，做到覆盖已有的文件的效果
                file = new File(reportDocxTemplatePath);
                if (!file.exists()) {
                    file.mkdirs();
                }
            }
            String fileName = files.getOriginalFilename();
            String abs_path = file.getAbsolutePath() + File.separator;// 获取绝对路径
            File newFile = new File(abs_path + File.separator + fileName);
            // TODO 上传后是否覆盖已有的文件
            //通过CommonsMultipartFile的方法直接写文件
            files.transferTo(newFile);
            LogContent data = new LogContent();
            data.setId("");
            data.setName(fileName);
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
     * 下载Doc模板
     *
     * @return
     */
    @GetMapping("/downloadPptx")
    public void downloadPptx(HttpServletResponse response,String templateName) {
        Session conn = null;
        try {
            File directory = new File(reportPptxTemplatePath);
            // 获取目录中的所有文件和子目录
            File[] files = directory.listFiles();
            // 判断目录是否为空或不存在
            File downloadFile = null;
            if (files != null && files.length > 0) {
                for (File file : files) {
                    if (file.isFile() && file.getName().equals(templateName)) {  // 检查文件扩展名是否为.pptx
                        downloadFile =file;
                        break;
                    }
                }
            }
            if (downloadFile.exists()) {
                BufferedInputStream br = new BufferedInputStream(new FileInputStream(downloadFile));
                byte[] buf = new byte[1024];
                int len = 0;
                // 纯下载方式
                response.setContentType("application/x-msdownload");
                response.setHeader("Content-Disposition", "attachment; filename=" + downloadFile.getName());
                OutputStream out = response.getOutputStream();
                while ((len = br.read(buf)) > 0){
                    out.write(buf, 0, len);
                }
                br.close();
                out.close();
            }else {
                response.reset(); // 非常重要
                response.sendError(204, "File not found !");
            }
        } catch (Exception e) {
            logger.error("下载失败：{}", e.getMessage(), e);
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
     * 下载Doc模板
     *
     * @return
     */
    @GetMapping("/downloadDocx")
    public void downloadDocx(HttpServletResponse response,String templateName) {
        Session conn = null;
        try {
            File directory = new File(reportDocxTemplatePath);
            // 获取目录中的所有文件和子目录
            File[] files = directory.listFiles();
            // 判断目录是否为空或不存在
            File downloadFile = null;
            if (files != null && files.length > 0) {
                for (File file : files) {
                    if (file.isFile() && file.getName().equals(templateName)) {  // 检查文件扩展名是否为.pptx
                        downloadFile =file;
                        break;
                    }
                }
            }
            if (downloadFile.exists()) {
                BufferedInputStream br = new BufferedInputStream(new FileInputStream(downloadFile));
                byte[] buf = new byte[1024];
                int len = 0;
                // 纯下载方式
                response.setContentType("application/x-msdownload");
                response.setHeader("Content-Disposition", "attachment; filename=" + downloadFile.getName());
                OutputStream out = response.getOutputStream();
                while ((len = br.read(buf)) > 0){
                    out.write(buf, 0, len);
                }
                br.close();
                out.close();
            }else {
                response.reset(); // 非常重要
                response.sendError(204, "File not found !");
            }
        } catch (Exception e) {
            logger.error("下载失败：{}", e.getMessage(), e);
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

    @PostMapping("/getTemplateInfo")
    
    
    public Result<?> getTemplateInfo(HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            Map<String, String> map= new HashMap<>(12);
            //获取pptx文件
            File pptxDirectory = new File(reportPptxTemplatePath);
            // 获取目录中的所有文件和子目录
            File[] pptxFiles = pptxDirectory.listFiles();
            // 判断目录是否为空或不存在
            if (pptxFiles != null && pptxFiles.length > 0) {
                for (File pptxFile : pptxFiles) {
                    if (pptxFile.isFile() && pptxFile.getName().endsWith(".pptx")) {  // 检查文件扩展名是否为.pptx
                        map.put("pptxFileName",pptxFile.getName());
                    }
                }
            }
            //获取docx文件
            File docxDirectory = new File(reportDocxTemplatePath);
            // 获取目录中的所有文件和子目录
            File[] docxFiles = docxDirectory.listFiles();
            // 判断目录是否为空或不存在
            if (docxFiles != null && docxFiles.length > 0) {
                for (File docxFile : docxFiles) {
                    if (docxFile.isFile() && docxFile.getName().endsWith(".docx")) {  // 检查文件扩展名是否为.pptx
                        map.put("docxFileName",docxFile.getName());
                    }
                }
            }
            return new Result<>(MessageEnum.SUCCESS, map);
        } catch (Exception e) {
            logger.error("get license is Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("checkoutReport.EIPLI") + e.getMessage());
        }
    }


    /**
     * 文件下载
     *
     * @return
     */
    @GetMapping("/download")
    
    
    public void download(HttpServletResponse response,Integer id) {
        CheckoutReportVo checkoutReportVo = checkoutReportService.getCheckoutReportVoByIds(id);
        Session conn = null;
        try {
                File downloadFile = new File(checkoutReportVo.getFileAccessPath());
                if (null != downloadFile && downloadFile.exists()) {
                    String fileName = downloadFile.getName();
                    BufferedInputStream br = new BufferedInputStream(new FileInputStream(downloadFile));
                    byte[] buf = new byte[1024];
                    int len = 0;
                    // 纯下载方式
                    response.setContentType("application/x-msdownload");
                    response.setHeader("Content-Disposition", "attachment; filename=" + fileName);
                    OutputStream out = response.getOutputStream();
                    while ((len = br.read(buf)) > 0){
                        out.write(buf, 0, len);
                    }
                    br.close();
                    out.close();
                }else {
                    response.reset(); // 非常重要
                    response.sendError(204, "File not found !");
                }
            LogContent data = new LogContent();
            data.setId(null != checkoutReportVo.getId() ? String.valueOf(checkoutReportVo.getId()):"" );
            data.setName(checkoutReportVo.getName());
            new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("下载失败：{}", e.getMessage(), e);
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

}
