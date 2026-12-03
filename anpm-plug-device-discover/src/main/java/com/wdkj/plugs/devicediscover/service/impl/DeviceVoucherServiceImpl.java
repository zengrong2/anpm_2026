package com.wdkj.plugs.devicediscover.service.impl;

import cn.afterturn.easypoi.excel.ExcelExportUtil;
import cn.afterturn.easypoi.excel.entity.TemplateExportParams;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.dao.IOrgQueryDao;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.service.ISecretKeyService;
import com.wdkj.plugs.core.service.impl.OrgQueryServiceImpl;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.devicediscover.dao.DeviceDao;
import com.wdkj.plugs.devicediscover.dao.DeviceVoucherDao;
import com.wdkj.plugs.devicediscover.service.IDeviceVoucherService;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.model.po.device.DeviceVoucher;
import com.wdkj.plugs.model.po.device.DeviceVoucherExport;
import com.wdkj.plugs.model.po.device.VoucherConverter;
import com.wdkj.plugs.model.vo.VRpingExcel;
import com.wdkj.plugs.model.vo.VVoucherExcel;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.language.LanguageUnits;
import com.wdkj.plugs.utils.string.StringUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.ResourceUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.util.*;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;


/**
 * @class: DeviceVoucherServiceImpl
 * @description:
 * @author: lh
 * @create: 2023-02-20 10:40
 **/

@Service
public class DeviceVoucherServiceImpl implements IDeviceVoucherService {
    @Autowired
    private LocaleMessage localeMessage;

    @Autowired
    private DeviceVoucherDao voucherDao;

    @Autowired
    private IOrgQueryDao iOrgQueryDao;
    private List<Integer> orgIds;
    @Autowired
    private HttpServletResponse response;

    @Autowired
    private OrgQueryServiceImpl orgQueryService;

    @Autowired
    ISecretKeyService secretKeyService;

    @Autowired
    private DeviceDao deviceDao;

    public static final String FILE_TEMPLATE_EXPORT = "fileTemplate/voucher_export.xlsx";

    public static final String FILE_TEMPLATE_EXPORT_EN = "fileTemplate/voucher_export_en.xlsx";

    public static final String FILE_TEMPLATE_DOWM = "fileTemplate/voucher.xlsx";

    public static final String FILE_TEMPLATE_DOWM_EN = "fileTemplate/voucher_en.xlsx";

    public static final int VOUNCHER_MAX_NUM = 50000;

    private static Logger logger = LoggerFactory.getLogger(DeviceVoucherServiceImpl.class);

    @Override
    public PageList<DeviceVoucher> list(Integer pageNo, Integer pageSize, String name, List<Integer> orgIds, Integer voucherType) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<DeviceVoucher> page = voucherDao.list(name, pageBounds, orgIds, voucherType);
        //导出时，判断当凭证类型为1 需要转换密码
        if (pageSize == 500000 && page != null && page.size() > 0) {
            for (DeviceVoucher deviceVoucher : page) {
                if (deviceVoucher.getVoucherType() == 1) {
                    deviceVoucher.setPassword(secretKeyService.enAnddeByServer(deviceVoucher.getPassword(), 2));

                }
            }
        }
        return page;
    }

    @Override
    public int add(DeviceVoucher voucher) {

        //数据校验
        validatedData(voucher);

        //校验机构id
        checkOrgId(voucher.getOrgId());

        //校验数据名称唯一性
        List<DeviceVoucher> deviceVoucher = voucherDao.getByNameAndOrgId(voucher.getName(), voucher.getOrgId());
        if (deviceVoucher.size() > 0) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.TheNameAlready"));
        }
        if (voucher.getSecurityLevel() == null && voucher.getVoucherType() == 3) {
            voucher.setSecurityLevel(0);
        }

        if (voucher.getVoucherType() == 1) {
            voucher.setPassword(secretKeyService.enAnddeByServer(voucher.getPassword(), 1));
        }
        //数据添加
        return voucherDao.add(voucher);
    }

    @Override
    public int update(DeviceVoucher voucher) {

        //根据id查询数据
        DeviceVoucher result = voucherDao.getById(voucher.getId());
        if (result == null) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.TDHBDPRI"));
        }

        checkOrgId(voucher.getOrgId());

        //校验数据名称唯一性
        List<DeviceVoucher> list = voucherDao.getByNameAndOrgId(voucher.getName(), voucher.getOrgId());
        for (DeviceVoucher deviceVoucher : list) {
            if (!StringUtils.isEmpty(deviceVoucher.getName()) && !deviceVoucher.getId().equals(voucher.getId())) {
                throw new ParamException(localeMessage.getMessage("deviceDiscover.TheNameAlready"));
            }
        }

        //数据校验
        validatedData(voucher);
        if (voucher.getVoucherType() == 1) {
            voucher.setPassword(secretKeyService.enAnddeByServer(voucher.getPassword(), 1));
        }
        return voucherDao.update(voucher);
    }

    @Override
    public List<Map<String, String>> getVoucher(List<Integer> orgIds) {
        this.orgIds = orgIds;

        return voucherDao.getVoucher(orgIds);
    }

    @Override
    public List<Map<String, String>> getVoucherByType(List<Integer> orgIds, Integer voucherType) {
        this.orgIds = orgIds;

        return voucherDao.getVoucherByType(orgIds, voucherType);
    }


    private void checkOrgId(Integer orgId) {
        if (orgId == null) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.PEYO"));
        }
        Org org = iOrgQueryDao.findOrgById(orgId);
        if (org == null) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.PETCOI"));
        }
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public int delete(Integer[] ids) {

        //TODO 查询发现规则是否有相关联的数据
        int j = voucherDao.queryRuleById(ids);
        if (j > 0) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.TAADRACBD"));
        }

//        int i = voucherDao.queryDevById(ids);
//        if(i > 0){
//            throw new ParamException("存在关联的设备，不能删除");
//        }
        int i = voucherDao.delete(ids);

        //TODO 根据凭证id置空设备表凭证id
        if (i > 0) {
            voucherDao.updateDevById(ids);
            voucherDao.updateDevByTsId(ids);
        }
        return i;
    }

    @Override
    public DeviceVoucher getById(Integer id) {
        return voucherDao.getById(id);
    }

    /**
     * 数据校验
     *
     * @param voucher
     */
    private void validatedData(DeviceVoucher voucher) {

        Integer type = voucher.getVoucherType();
        if (type == null) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.PETCVT"));
        } else if (type == 3) {
            validatedSnmp(voucher);
        } else if (type == 1) {
            validatedSSH(voucher);
        }
           /* switch (type){
                case 1:
                case 2:
                case 4:
                    throw new ParamException(localeMessage.getMessage("deviceDiscover.COSS"));
                case 3:
                    validatedSnmp(voucher);
                    break;
                default:
                    throw new ParamException(localeMessage.getMessage("deviceDiscover.PETCVT"));
            }*/
    }

    private void validatedSSH(DeviceVoucher voucher) {

        try {
            if (!StringUtils.isEmpty(voucher.getPassword())) {
                voucher.setPassword(secretKeyService.getRealValueByWeb(voucher.getPassword()));
            }
        } catch (ServiceException e) {
            logger.info("设备凭证密码转换  Error={}", e.getMessage());
        }

    }

    /**
     * 校验SNMP
     *
     * @param voucher
     */
    private void validatedSnmp(DeviceVoucher voucher) {

        Integer snmpPort = voucher.getSnmpPort();
        Integer snmpVersion = voucher.getSnmpVersion();

        ResultCk resultCk = CheckUtil.checkPort(snmpPort);
        if (!resultCk.isSuccess()) {
            throw new ParamException(resultCk.getMsg());
        }

        switch (snmpVersion) {
            case 0:
            case 1:
            case 2:
                extractedSnmpOneorTwo(voucher);
                break;
            case 3:
                extractedSnmp3(voucher);
                break;
            default:
                throw new ParamException(localeMessage.getMessage("deviceDiscover.PETCSV"));
        }
    }

    /**
     * 校验SNMP3
     *
     * @param voucher
     */
    private void extractedSnmp3(DeviceVoucher voucher) {
        Integer level = voucher.getSecurityLevel();

        /*if (!StringUtils.isEmpty(voucher.getSnmpCommunity())){
            throw new ParamException(localeMessage.getMessage("deviceDiscover.PECSVD"));
        }*/

        switch (level) {
            case 1:
                checkName(voucher.getName(), voucher.getContextName());
                break;
            case 2:
                checkName(voucher.getName(), voucher.getContextName());
                checkPassword(voucher.getPassword(), voucher.getVerifyProtocol());
                break;
            case 3:
                checkName(voucher.getName(), voucher.getContextName());
                checkUserName(voucher.getUserName());
                checkPassword(voucher.getPassword(), voucher.getVerifyProtocol());
                checkPrivateProtocol(voucher.getPrivateProtocol(), voucher.getEncipherPassword());
                break;
            default:
                throw new ParamException(localeMessage.getMessage("deviceDiscover.PETCSL"));
        }
    }

    /**
     * 校验私有协议和加密密码
     *
     * @param privateProtocol
     * @param encipherPassword
     */
    private void checkPrivateProtocol(Integer privateProtocol, String encipherPassword) {

        extracted1(encipherPassword, localeMessage.getMessage("deviceDiscover.PETEP"), localeMessage.getMessage("deviceDiscover.PETCEP"));
        if (encipherPassword.length() < FIGURE_1 || encipherPassword.length() > FIGURE_30) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.PETCEP"));
        }
        if (privateProtocol == null) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.PEPA"));
        } else {
            if (privateProtocol != FIGURE_1 && privateProtocol != FIGURE_2 && privateProtocol != FIGURE_3) {
                throw new ParamException(localeMessage.getMessage("deviceDiscover.PETCPA"));
            }
        }
    }

    /**
     * 校验密码和验证协议
     */
    private void checkPassword(String password, Integer verifyProtocol) {

        //校验密码
        extracted1(password, localeMessage.getMessage("deviceDiscover.PEVP"), localeMessage.getMessage("deviceDiscover.PETCVP"));
        if (password.length() < FIGURE_1 || password.length() > FIGURE_30) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.PETCVP"));
        }
        //校验验证协议
        boolean flag1 = verifyProtocol != FIGURE_1 && verifyProtocol != FIGURE_2;
        if (verifyProtocol == null || flag1) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.PETCVP"));
        }

    }

    /**
     * 校验用户名和上下文名称
     *
     * @param username
     */
    private void checkUserName(String username) {

        extracted1(username, localeMessage.getMessage("backup.pleaseEnterUser"), localeMessage.getMessage("deviceDiscover.PECU"));
        if (username.length() < FIGURE_1 || username.length() > FIGURE_30) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.PECU"));
        }
    }

    /**
     * 校验凭证名称和上下文名称
     *
     * @param name
     * @param contextName
     */
    private void checkName(String name, String contextName) {

        extracted(name, localeMessage.getMessage("deviceDiscover.PETCN"), localeMessage.getMessage("deviceDiscover.PETCCN"));
        if (name.length() < FIGURE_1 || name.length() > FIGURE_50) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.PETCCN"));
        }
        if (!StringUtils.isEmpty(contextName)) {
            Boolean aBoolean = CheckUtil.checkName(contextName);
            if (!aBoolean) {
                throw new ParamException(localeMessage.getMessage("deviceDiscover.PETCCN"));
            }
            if (contextName.length() < FIGURE_1 || contextName.length() > FIGURE_30) {
                throw new ParamException(localeMessage.getMessage("deviceDiscover.PETCCN"));
            }
        }
    }

    /**
     * 校验字符串
     *
     * @param name：字符串字段
     * @param text1：为空返回信息
     * @param text2：有特殊字符返回信息
     */
    private void extracted(String name, String text1, String text2) {
        if (StringUtils.isEmpty(name)) {
            throw new ParamException(text1);
        } else {
            Boolean aBoolean = CheckUtil.checkName(name);
            if (!aBoolean) {
                throw new ParamException(text2);
            }

        }
    }

    /**
     * 校验字符串,不验证特殊字符
     *
     * @param name：字符串字段
     * @param text1：为空返回信息
     */
    private void extracted1(String name, String text1, String text2) {
        if (StringUtils.isEmpty(name)) {
            throw new ParamException(text1);
        } else {
            Boolean aBoolean = checkName(name);
            if (!aBoolean) {
                throw new ParamException(text2);
            }

        }
    }

    /**
     * 检查 name类型 字符串 规则 不能含有空格  不能有特殊字符
     *
     * @param name
     * @return
     */
    public static Boolean checkName(String name) {
        if (org.apache.commons.lang3.StringUtils.isNotEmpty(name)) {
            //不能有空格
            if (name.contains(" ")) {
                return false;
            }
//		不能有特殊字符 ~!@#$%^&*()_+<>:”{}|
//            String pattern = ".*[*?!&￥$%^#/@（()\";:><\\]\\[}{\\-=+\\\\|》《。，、？’‘“”~`）].*$";
//            if (Pattern.matches(pattern, name)) {
//                return false;
//            }
        }
        return true;
    }

    private void extractedSnmpOneorTwo(DeviceVoucher voucher) {
        extracted(voucher.getSnmpCommunity(), localeMessage.getMessage("deviceDiscover.PETSC"), localeMessage.getMessage("deviceDiscover.PETCSC"));
        if (voucher.getSnmpCommunity().length() < 1 || voucher.getSnmpCommunity().length() > FIGURE_32) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.PETCC"));
        }
       /* if(voucher.getSecurityLevel() != null ||
           !StringUtils.isEmpty(voucher.getUserName()) ||
           !StringUtils.isEmpty(voucher.getPassword()) ||
           !StringUtils.isEmpty(voucher.getContextName()) ||
           voucher.getVerifyProtocol() != null ||
           !StringUtils.isEmpty(voucher.getEncipherPassword()) ||
           voucher.getPrivateProtocol() !=null){
            throw new ParamException(localeMessage.getMessage("deviceDiscover.PECSVOVD"));
        }*/
    }


    @Override
    public void exportByTemplate(List<DeviceVoucher> voucherList) {
        try {

            String fileName = FILE_TEMPLATE_EXPORT;
            if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
                fileName = FILE_TEMPLATE_EXPORT_EN;
            }

            // 1. 获取模板文件路径
            String templatePath = "";
            File templateFile = null;
            try {
                templateFile = ResourceUtils.getFile(ResourceUtils.CLASSPATH_URL_PREFIX + fileName);
            } catch (Exception e) {
                logger.error("GetResource[ClassPathResource] voucher export template Error={}", e.getMessage());
            }
            if (templateFile == null) {
                templatePath = System.getProperty("user.dir") + File.separator + fileName;
            }

            // 2. 配置模板参数
            TemplateExportParams params = new TemplateExportParams(templatePath);
            params.setColForEach(true); // 按列遍历

            // 3. 准备数据
            Map<String, Object> data = new HashMap<>();

            // 转换数据
            List<DeviceVoucherExport> exportList = new ArrayList<>();
            for (DeviceVoucher voucher : voucherList) {
                exportList.add(DeviceVoucherExport.fromEntity(voucher));
            }
            data.put("voucherList", exportList);

            // 4. 生成工作簿
            Workbook workbook = ExcelExportUtil.exportExcel(params, data);

            // 5. 导出到response
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setHeader("Content-Disposition", "attachment;filename=deviceVoucher.xlsx");

            workbook.write(response.getOutputStream());
            workbook.close();

        } catch (FileNotFoundException e) {
            logger.error(" 导出失败", e);
        } catch (Exception e) {
            logger.error(" 导出失败", e);
            throw new RuntimeException("导出失败", e);
        }
    }

    @Override
    public void download(HttpServletResponse response) throws IOException {
        String fileName = FILE_TEMPLATE_DOWM;
        if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
            fileName = FILE_TEMPLATE_DOWM_EN;
        }
        downloadExcelImportTemplate(response, fileName);
    }

    @Override
    public VVoucherExcel readExcel(MultipartFile file, HttpServletRequest request) throws Exception {

        InputStream inputStream = file.getInputStream();
        //解析excel数据
        List<List<Object>> excelList = getExcelList(inputStream);
        //获取表头
        List<Object> title = null;
        Boolean flag = true; //是否是模板导入

        if (excelList.get(0).size() > 14) {
            flag = false;
        }
        //获取表头、数据

        title = excelList.get(2);
        //移除表头
        excelList.remove(0);
        excelList.remove(0);
        if (flag) {
            excelList.remove(0);
        }

        //补全空数据
        excelList = makeUp(title, excelList);
        User user = Context.getCurrentUser(request);
        List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
        //数据校验与封装
        return verificationAndEncapsulation(title, excelList, orgIds, flag, user);
    }


    private void downloadExcelImportTemplate(HttpServletResponse response, String filename) {

        try {
            response.setContentType("application/vnd.ms-excel;charset=UTF-8");
            response.setHeader("Content-disposition", "attachment;filename=voucher.xlsx");
            OutputStream os = response.getOutputStream();
            Workbook book = getExportExcelWorkbook(filename);
            ExcelUtils.devWriteDataToWorkbook(null, Collections.EMPTY_LIST, book, 0);
            ExcelUtils.writeWorkbookToOutputStream(book, os);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] Error=>", e);
        }
    }

    public Workbook getExportExcelWorkbook(String excelPath) {
        String excelExportPath = excelPath;
        Workbook book = null;
        File file = null;
        try {
            file = ResourceUtils.getFile(ResourceUtils.CLASSPATH_URL_PREFIX + excelExportPath);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource]  {}  Error={}", excelExportPath, e.getMessage());
        }
        if (file == null) {
            String path = System.getProperty("user.dir") + File.separator + excelExportPath;
            file = new File(path);
        }
        try {
            InputStream is = new FileInputStream(file);
            book = new XSSFWorkbook(is);
        } catch (FileNotFoundException e) {
            logger.error("文件： {}，没有找到  Error=>", excelExportPath, e);
        } catch (IOException e) {
            logger.error("Error=>", e);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] Error=>", e);
        }
        if (Objects.isNull(book)) {
            logger.error("------------------------------");
            logger.error("GetResource[ClassPathResource:{}] Workbook is null", excelExportPath);
            logger.error("------------------------------");
        }
        return book;
    }

    private List<List<Object>> getExcelList(InputStream inputStream) throws Exception {
        List<List<Object>> excleList = ExcelUtils.readXlsxFirstSheet(inputStream);
        //模板校验表头
        if (excleList.get(0).size() == 14) {//模板导入
            checkTitleList(excleList.get(2));
        } else if (excleList.get(0).size() == 21) {//导出导入
            checkTitleList(excleList.get(1));
        } else {
            throw new ParamException(localeMessage.getMessage("backup.DNMTTPDTT"));
        }
        return excleList;
    }

    /**
     * 校验模板表头是否对应
     */
    private void checkTitleList(List<Object> titleList) throws Exception {
        List<String> titleTemplateList = getTitleList();

        if (titleList == null || titleList.size() == 0) {
            throw new Exception(localeMessage.getMessage("deviceDiscover.THINF"));
        }
        if (titleTemplateList == null || titleTemplateList.size() == 0) {
            throw new Exception(localeMessage.getMessage("deviceDiscover.NMTF"));
        }
        if (titleList.size() != titleTemplateList.size()) {
            throw new Exception(localeMessage.getMessage("deviceDiscover.NMTF"));
        }
        for (int i = 0; i < titleTemplateList.size(); i++) {
            if (titleList.get(i) == null || !titleTemplateList.get(i).equals(String.valueOf(titleList.get(i)))) {
                throw new Exception(localeMessage.getMessage("backup.DNMTTPDTT"));
            }
        }
    }

    public List<String> getTitleList() throws IOException {

        String fileName = FILE_TEMPLATE_DOWM;
        if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
            fileName = FILE_TEMPLATE_DOWM_EN;
        }

        File file = null;
        try {
            file = ResourceUtils.getFile(ResourceUtils.CLASSPATH_URL_PREFIX + fileName);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] Voucher.xlsx  Error={}", e);
        }
        if (file == null) {
            String path = System.getProperty("user.dir") + File.separator + fileName;
            file = new File(path);
        }
        InputStream is = new FileInputStream(file);
        List<List<Object>> excelTemplate = ExcelUtils.readXlsxFirstSheet(is);
        List<String> title = new ArrayList<>();
        for (Object obj : excelTemplate.get(2)) {
            title.add(String.valueOf(obj));
        }
        return title;
    }

    private List<List<Object>> makeUp(List<Object> title, List<List<Object>> excelList) {
        for (int i = 0; i < excelList.size(); i++) {
            List<Object> list = excelList.get(i);
            excelList.set(i, null);
            // 处理 list 为 null 的情况
            if (list == null) {
                list = new ArrayList<>();
            }
            //补全数组长度
            while (list.size() < title.size()) {
                list.add("");
            }
            //设置为null数据
            for (int j = 0; j < list.size(); j++) {
                Object obj = list.get(j);
                if (obj == null) {
                    list.set(j, "");
                } else {
                    list.set(j, String.valueOf(obj));
                }
                //清空空数据
                if (StringUtils.isNotEmpty(String.valueOf(obj)) && excelList.get(i) == null) {
                    excelList.set(i, list);
                }
            }
        }
        excelList.removeAll(Collections.singleton(null));
        return excelList;
    }


    private VVoucherExcel verificationAndEncapsulation(List<Object> title, List<List<Object>> excelList, List<Integer> orgIds, Boolean flag, User user) {
        try {
            title.add(localeMessage.getMessage("deviceDiscover.ErrorMessage"));
            VVoucherExcel excelPojo = new VVoucherExcel();
            List<List<Object>> repeatVoList = new ArrayList<>();//异常数据
            List<DeviceVoucher> completeList = new ArrayList<>();//正常数据

            // 用于跟踪已处理的唯一键，保留第一条数据
            Set<String> processedKeys = new HashSet<>();

            for (int i = 0; i < excelList.size(); i++) {
                DeviceVoucher dv = new DeviceVoucher();

                List<Object> originalData = excelList.get(i);
                List<Object> currentData = new ArrayList<>(originalData);
                // 1、检查数据量限制,直接判断文件中的数据量，不能超过5万
                if (i + 1 > VOUNCHER_MAX_NUM) {
                    String limitError = localeMessage.getMessage("deviceVoucher.exceed.limit");
                    currentData.add(limitError);
                    currentData.add(i + 4);
                    repeatVoList.add(currentData);
                    continue;
                }
                // 2、数据验证
                List<Object> validationResult = checkdata(excelList.get(i), orgIds, dv);
                if (validationResult != null) {
                    // 验证失败，加入错误列表
                    validationResult.add(i + 4);
                    repeatVoList.add(validationResult);
                } else {
                    // 验证成功，检查是否重复（同一机构下不能有相同名称的凭证）
                    String uniqueKey = dv.getOrgId() + "_" + dv.getName();

                    if (processedKeys.contains(uniqueKey)) {
                        // 发现重复数据，将当前行标记为重复错误
                        String duplicateError = localeMessage.getMessage("deviceVoucher.duplicate.entry");
                        currentData.add(duplicateError);
                        currentData.add(i + 4);
                        repeatVoList.add(currentData);
                    } else {
                        // 非重复数据，添加到正常数据列表并记录唯一键
                        processedKeys.add(uniqueKey);
                        dv.setCreatorId(user.getId());
                        completeList.add(dv);
                    }
                }
            }

            // 设置结果
            excelPojo.setExcleList(completeList);
            excelPojo.setRepeatVoList(repeatVoList);

            // 添加统计信息
            String stats = String.format("共%d条数据，处理%d条有效数据，%d条标记错误",
                    excelList.size(), completeList.size(), repeatVoList.size());
            logger.error("凭证导入情况", stats);

            return excelPojo;

        } catch (Exception e) {
            throw e;
        }
    }


    private List<Object> checkdata(List<Object> data, List<Integer> orgIds, DeviceVoucher dv) {

        String errorMsg = "";

        // 1. 检查机构
        String orgName = checkOrg(dv, data, orgIds);
        if (StringUtils.isNotEmpty(orgName)) {
            errorMsg = orgName + "；" + errorMsg;
        }

        // 2. 检查凭证类型
        String voucherType = checkVoucherType(dv, data);
        if (StringUtils.isNotEmpty(voucherType)) {
            errorMsg = voucherType + "；" + errorMsg;
            data.add(errorMsg);
            return data;
        }

        // 3. 检查凭证名称
        String voucherName = checkVoucherName(dv, data);
        if (StringUtils.isNotEmpty(voucherName)) {
            errorMsg = voucherName + "；" + errorMsg;
        }

        // 4. 检查描述  不必填
        String description = checkDescription(dv, data);
        if (StringUtils.isNotEmpty(description)) {
            errorMsg = description + "；" + errorMsg;
        }

        /*
         * 凭证类型为3时，SNMP端口、SNMP版本、SNMP社区字符串、安全级别、用户名、上下文名称、HASH算法、HASH密码、加密算法、加密密码、
         * 证类型为1时协议、端口、超时时间（秒）、用户名、使用共有密钥进行认证、密码、私有Key不必填
         */
        if (dv.getVoucherType() == 3) {

            // 5. 检查SNMP端口
            String snmpPort = checkSnmpPort(dv, data);
            if (StringUtils.isNotEmpty(snmpPort)) {
                errorMsg = snmpPort + "；" + errorMsg;
            }

            // 6. 检查SNMP版本
            String snmpVersion = checkSnmpVersion(dv, data);
            if (StringUtils.isNotEmpty(snmpVersion)) {
                errorMsg = snmpVersion + "；" + errorMsg;
            }

            // 7. 检查SNMP社区字符串（仅SNMP v1/v2）
            String community = checkCommunity(dv, data);
            if (StringUtils.isNotEmpty(community)) {
                errorMsg = community + "；" + errorMsg;
            }

            // 8. 检查安全级别（仅SNMP v3）
            String securityLevel = checkSecurityLevel(dv, data);
            if (StringUtils.isNotEmpty(securityLevel)) {
                errorMsg = securityLevel + "；" + errorMsg;
            }

            // 9. 检查用户名（SNMP v3）
            String username = checkUsername(dv, data);
            if (StringUtils.isNotEmpty(username)) {
                errorMsg = username + "；" + errorMsg;
            }

            // 10. 检查上下文名称
            String contextName = checkContextName(dv, data);
            if (StringUtils.isNotEmpty(contextName)) {
                errorMsg = contextName + "；" + errorMsg;
            }

            // 11. 检查验证协议（仅安全级别2或3）
            String verifyProtocol = checkVerifyProtocol(dv, data);
            if (StringUtils.isNotEmpty(verifyProtocol)) {
                errorMsg = verifyProtocol + "；" + errorMsg;
            }

            // 12. 检查验证密码（仅安全级别2或3）
            String encipherPassword = checkEncipherPassword(dv, data);
            if (StringUtils.isNotEmpty(encipherPassword)) {
                errorMsg = encipherPassword + "；" + errorMsg;
            }

            // 13. 检查私有协议（仅安全级别3）
            String privateProtocol = checkPrivateProtocol(dv, data);
            if (StringUtils.isNotEmpty(privateProtocol)) {
                errorMsg = privateProtocol + "；" + errorMsg;
            }

            // 14. 检查私有密码（仅安全级别3）
            String privatePassword = checkPrivatePassword(dv, data);
            if (StringUtils.isNotEmpty(privatePassword)) {
                errorMsg = privatePassword + "；" + errorMsg;
            }
        } else if (dv.getVoucherType() == 1) {

            // 15. 检查协议类型
            String protocol = checkProtocol(dv, data);
            if (StringUtils.isNotEmpty(protocol)) {
                errorMsg = protocol + "；" + errorMsg;
            }

            // 16. 检查端口号
            String port = checkPort(dv, data);
            if (StringUtils.isNotEmpty(port)) {
                errorMsg = port + "；" + errorMsg;
            }

            // 17. 检查超时时间
            String timeout = checkTimeout(dv, data);
            if (StringUtils.isNotEmpty(timeout)) {
                errorMsg = timeout + "；" + errorMsg;
            }

            // 18. 检查TS用户名（Telnet/SSH用户名）
            String tsUsername = checkTsUsername(dv, data);
            if (StringUtils.isNotEmpty(tsUsername)) {
                errorMsg = tsUsername + "；" + errorMsg;
            }

            // 19. 检查认证方式（仅SSH协议）检查密码或私钥（基于认证方式）
            String authType = checkAuthType(dv, data);
            if (StringUtils.isNotEmpty(authType)) {
                errorMsg = authType + "；" + errorMsg;
            }

        }
        // 如果存在错误信息，可以处理错误（抛出异常或返回错误列表）
        if (StringUtils.isNotEmpty(errorMsg)) {
            data.add(errorMsg);
            return data;
        }

        return null;
    }

    /**
     * 检查机构并赋值
     */
    private String checkOrg(DeviceVoucher dv, List<Object> list, List<Integer> orgIds) {

        if (Objects.isNull(list.get(0)) || "".equals(list.get(0))) {
            return localeMessage.getMessage("deviceDiscover.PEO");
        }
        String orgName = String.valueOf(list.get(0));
        List<Org> orgList = deviceDao.queryOrgByName(orgName, orgIds);
        if (orgList == null || orgList.size() == 0) {
            return localeMessage.getMessage("deviceDiscover.ODNE");
        }
        dv.setOrgId(orgList.get(0).getId());
        return "";
    }

    /**
     * 检查凭证类型
     */
    private String checkVoucherType(DeviceVoucher dv, List<Object> list) {

        if (Objects.isNull(list.get(1)) || "".equals(list.get(1))) {
            return localeMessage.getMessage("deviceVoucher.voucherType.null");
        }
        String voucherType = String.valueOf(list.get(1));
        Integer voucherTypeCode = VoucherConverter.reverseConvertVoucherType(voucherType);
        if (voucherTypeCode == null) {
            return localeMessage.getMessage("deviceVoucher.voucherType.exits");
        }
        dv.setVoucherType(voucherTypeCode);
        return "";
    }


    /**
     * 凭证名称校验
     */
    private String checkVoucherName(DeviceVoucher dv, List<Object> list) {
        if (Objects.isNull(list.get(2)) || "".equals(list.get(2))) {
            return localeMessage.getMessage("deviceVoucher.VoucherName.null");
        }
        String name = String.valueOf(list.get(2));
        if (name.length() > 50) {
            return localeMessage.getMessage("deviceVoucher.VoucherName.TooLong");
        }
        //校验数据名称唯一性
        List<DeviceVoucher> deviceVoucher = voucherDao.getByNameAndOrgId(name, dv.getOrgId());
        if (deviceVoucher.size() > 0) {
            return localeMessage.getMessage("deviceDiscover.TheNameAlready");
        }
        dv.setName(name);
        return "";
    }

    /**
     * 描述校验
     */
    private String checkDescription(DeviceVoucher dv, List<Object> list) {
        if (!Objects.isNull(list.get(3))) {
            String description = String.valueOf(list.get(3));
            if (description.length() > 200) {
                return localeMessage.getMessage("deviceVoucher.descTooLong");
            }
            dv.setDescribe(description);
        }
        return "";
    }

    /**
     * 检查端口号
     */
    private String checkSnmpPort(DeviceVoucher dv, List<Object> list) {
        if (Objects.isNull(list.get(4)) || "".equals(list.get(4))) {
            return localeMessage.getMessage("deviceVoucher.port.null");
        }
        String portStr = String.valueOf(list.get(4));
        if (!isNumeric(portStr)) {
            return localeMessage.getMessage("deviceVoucher.port.notNumber");
        }
        int port = Integer.parseInt(portStr);
        if (port < 1 || port > 65535) {
            return localeMessage.getMessage("deviceVoucher.port.rangeError");
        }
        dv.setSnmpPort(port);
        return "";
    }

    /**
     * 检查SNMP版本
     */
    private String checkSnmpVersion(DeviceVoucher dv, List<Object> list) {
        if (Objects.isNull(list.get(5)) || "".equals(list.get(5))) {
            return localeMessage.getMessage("deviceVoucher.snmpVersion.null");
        }
        String versionStr = String.valueOf(list.get(5));
        Integer snmpVersionCode = VoucherConverter.reverseConvertSnmpVersion(versionStr);
        if (snmpVersionCode == null) {
            return localeMessage.getMessage("deviceVoucher.snmpVersion.invalid");
        }
        dv.setSnmpVersion(snmpVersionCode);
        return "";
    }

    /**
     * 验证并设置 SNMP 社区字符串
     * <p>
     * 社区字符串要求：
     * - 不为空
     * - 长度在 1-32 字符之间
     * - 不能包含空格
     * - 区分大小写
     */
    private String checkCommunity(DeviceVoucher dv, List<Object> list) {

        if (dv.getSnmpVersion() != null && (dv.getSnmpVersion() == 1 || dv.getSnmpVersion() == 2)) {

            if (Objects.isNull(list.get(6)) || "".equals(list.get(6))) {
                return localeMessage.getMessage("deviceVoucher.community.null");
            }
            String community = String.valueOf(list.get(6));
            int length = community.length();
            if (length < 1 || length > 32) {
                return localeMessage.getMessage("deviceVoucher.community.lengthInvalid");
            }
            // 验证是否包含空格
            if (community.contains(" ")) {
                return localeMessage.getMessage("deviceVoucher.community.containsSpace");
            }
            if (!community.matches("^\\S+$")) { // \S 表示非空白字符
                return localeMessage.getMessage("deviceVoucher.community.containsWhitespace");
            }
            dv.setSnmpCommunity(community);
        }
        return "";
    }


    /**
     * 检查安全级别
     */
    private String checkSecurityLevel(DeviceVoucher dv, List<Object> list) {
        if (dv.getSnmpVersion() != null && dv.getSnmpVersion() == 3) {
            if (Objects.isNull(list.get(7)) || "".equals(list.get(7))) {
                return localeMessage.getMessage("deviceVoucher.securityLevel.null");
            }
            String levelStr = String.valueOf(list.get(7));
            Integer securityLevelCode = VoucherConverter.reverseConvertSecurityLevel(levelStr);
            if (securityLevelCode == null) {
                return localeMessage.getMessage("deviceVoucher.securityLevel.invalid");
            }
            dv.setSecurityLevel(securityLevelCode);
        }

        return "";
    }

    /**
     * 检查用户名
     */
    private String checkUsername(DeviceVoucher dv, List<Object> list) {
        if (dv.getSnmpVersion() != null && dv.getSnmpVersion() == 3) {
            if (Objects.isNull(list.get(8)) || "".equals(list.get(8))) {
                return localeMessage.getMessage("deviceVoucher.username.null");
            }
            //字符限制50
            if (String.valueOf(list.get(8)).length() > 50) {
                return localeMessage.getMessage("deviceVoucher.username.lengthInvalid");
            }
            dv.setUserName(String.valueOf(list.get(8)));
        }
        return "";
    }

    /**
     * 检查上下文名称
     */
    private String checkContextName(DeviceVoucher dv, List<Object> list) {
        if (!Objects.isNull(list.get(9))) {
            String contextName = String.valueOf(list.get(9));
            dv.setContextName(contextName);
        }
        return "";
    }

    /**
     * 检查HASH算法
     */
    private String checkVerifyProtocol(DeviceVoucher dv, List<Object> list) {
        if (dv.getSecurityLevel() != null && (dv.getSecurityLevel() == 2 || dv.getSecurityLevel() == 3)) {
            if (Objects.isNull(list.get(10)) || "".equals(list.get(10))) {
                return localeMessage.getMessage("deviceVoucher.verifyProtocol.null");
            }
            String protocolStr = String.valueOf(list.get(10));
            Integer protocolCode = VoucherConverter.reverseConvertHashAlgorithm(protocolStr);
            if (protocolCode == null) {
                return localeMessage.getMessage("deviceVoucher.verifyProtocol.invalid");
            }
            dv.setVerifyProtocol(protocolCode);
        }
        return "";
    }

    /**
     * 检查HASH密码
     */
    private String checkEncipherPassword(DeviceVoucher dv, List<Object> list) {
        if (dv.getSecurityLevel() != null && (dv.getSecurityLevel() == 2 || dv.getSecurityLevel() == 3)) {
            if (Objects.isNull(list.get(11)) || "".equals(list.get(11))) {
                return localeMessage.getMessage("deviceVoucher.authPassword.null");
            }
            String password = String.valueOf(list.get(11));
            if (password.length() > 30) {
                return localeMessage.getMessage("deviceVoucher.authPassword.tooLong");
            }
            dv.setPassword(password);
        }
        return "";
    }

    /**
     * 检查私有协议
     */
    private String checkPrivateProtocol(DeviceVoucher dv, List<Object> list) {
        if (dv.getSecurityLevel() != null && dv.getSecurityLevel() == 3) {
            if (Objects.isNull(list.get(12)) || "".equals(list.get(12))) {
                return localeMessage.getMessage("deviceVoucher.privateProtocol.null");
            }
            String protocolStr = String.valueOf(list.get(12));
            Integer protocolCode = VoucherConverter.reverseConvertEncryptionAlgorithm(protocolStr);
            if (protocolCode == null) {
                return localeMessage.getMessage("deviceVoucher.privateProtocol.invalid");
            }
            dv.setPrivateProtocol(protocolCode);
        }
        return "";
    }

    /**
     * 检查加密密码
     */
    private String checkPrivatePassword(DeviceVoucher dv, List<Object> list) {
        if (dv.getSecurityLevel() != null && dv.getSecurityLevel() == 3) {
            if (Objects.isNull(list.get(13)) || "".equals(list.get(13))) {
                return localeMessage.getMessage("deviceVoucher.privatePassword.null");
            }
            String password = String.valueOf(list.get(13));
            if (password.length() > 30) {
                return localeMessage.getMessage("deviceVoucher.privatePassword.tooLong");
            }
            dv.setEncipherPassword(password);
        }
        return "";
    }

    /**
     * 检查协议类型
     */
    private String checkProtocol(DeviceVoucher dv, List<Object> list) {
        if (Objects.isNull(list.get(14)) || "".equals(list.get(14))) {
            return localeMessage.getMessage("deviceVoucher.protocol.null");
        }
        String protocolStr = String.valueOf(list.get(14));
        Integer protocolCode = VoucherConverter.reverseConvertProtocol(protocolStr);
        if (protocolCode == null) {
            return localeMessage.getMessage("deviceVoucher.protocol.invalid");
        }
        dv.setProtocol(protocolCode);
        return "";
    }

    /**
     * 检查端口号
     */
    private String checkPort(DeviceVoucher dv, List<Object> list) {
        if (Objects.isNull(list.get(15)) || "".equals(list.get(15))) {
            return localeMessage.getMessage("deviceVoucher.port.null");
        }
        String portStr = String.valueOf(list.get(15));
        if (!isNumeric(portStr)) {
            return localeMessage.getMessage("deviceVoucher.port.notNumber");
        }
        int port = Integer.parseInt(portStr);
        if (port < 1 || port > 65535) {
            return localeMessage.getMessage("deviceVoucher.port.rangeError");
        }
        dv.setPort(port + "");
        return "";
    }


    /**
     * 检查超时时间
     */
    private String checkTimeout(DeviceVoucher dv, List<Object> list) {
        if (Objects.isNull(list.get(16)) || "".equals(list.get(16))) {
            return localeMessage.getMessage("deviceVoucher.timeout.null");
        }
        String timeoutStr = String.valueOf(list.get(16));
        if (!isNumeric(timeoutStr)) {
            return localeMessage.getMessage("deviceVoucher.timeout.notNumber");
        }
        int timeout = Integer.parseInt(timeoutStr);
        if (timeout < 1 || timeout > 10) {
            return localeMessage.getMessage("deviceVoucher.timeout.rangeError");
        }
        dv.setTimeOut(timeout);
        return "";
    }


    /**
     * 检查用户名
     */
    private String checkTsUsername(DeviceVoucher dv, List<Object> list) {
        if (Objects.isNull(list.get(17)) || "".equals(list.get(17))) {
            return localeMessage.getMessage("deviceVoucher.username.null");
        }
        //字符限制50
        if (String.valueOf(list.get(17)).length() > 50) {
            return localeMessage.getMessage("deviceVoucher.username.lengthInvalid");
        }
        dv.setUserName(String.valueOf(list.get(17)));
        return "";
    }

    /**
     * 检查认证方式
     */
    private String checkAuthType(DeviceVoucher dv, List<Object> list) {
        if (dv.getProtocol() != null && dv.getProtocol() == 1) {
            if (Objects.isNull(list.get(18)) || "".equals(list.get(18))) {
                return localeMessage.getMessage("deviceVoucher.authType.null");
            }
            String authStr = String.valueOf(list.get(18));


            Integer authCode = VoucherConverter.reverseConvertSharePassword(authStr);
            if (authCode == null) {
                return localeMessage.getMessage("deviceVoucher.authType.invalid");
            }

            dv.setSharePasswordVerify(authCode);

            if (authCode == 0) {
                return checkPassword(dv, list);
            } else if (authCode == 1) {
                return checkPrivateKey(dv, list);
            }

        } else if (dv.getProtocol() != null && dv.getProtocol() == 2) {
            return checkPassword(dv, list);
        }
        return "";
    }

    /**
     * 检查密码
     */
    private String checkPassword(DeviceVoucher dv, List<Object> list) {
        if (Objects.isNull(list.get(19)) || "".equals(list.get(19))) {
            return localeMessage.getMessage("deviceVoucher.password.null");
        }
        String password = String.valueOf(list.get(19));
        if (password.length() > 50) {
            return localeMessage.getMessage("deviceVoucher.password.tooLong");
        }
        dv.setPassword(secretKeyService.enAnddeByServer(password, 1));
        return "";
    }

    /**
     * 检查私钥
     */
    private String checkPrivateKey(DeviceVoucher dv, List<Object> list) {
        if (Objects.isNull(list.get(20)) || "".equals(list.get(20))) {
            return localeMessage.getMessage("deviceVoucher.privateKey.null");
        }
        String privateKey = String.valueOf(list.get(20));
        if (privateKey.length() > 5000) {
            return localeMessage.getMessage("deviceVoucher.privateKey.tooLong");
        }
        dv.setPassword(secretKeyService.enAnddeByServer(privateKey, 1));
        return "";
    }


    /**
     * 数字校验工具方法
     */
    private boolean isNumeric(String str) {
        if (StringUtils.isBlank(str)) {
            return false;
        }
        try {
            Integer.parseInt(str);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }


    @Override
    public void excelSave(List<DeviceVoucher> excleList, HttpServletRequest request, User user) throws Exception {

        if (excleList != null && excleList.size() > 0) {
            voucherDao.batchInsert(excleList);
        }

    }


    /**
     * 异常数据导出
     */
    @Override
    public void repeatExcelExport(HttpServletResponse res, String jsonStr) {
        JSONObject jsonObject = JSON.parseObject(jsonStr);
        VRpingExcel excelPojo = JSONObject.toJavaObject(jsonObject, VRpingExcel.class);
        List<String> titleList = null;
        try {
            titleList = new ArrayList<>();
            titleList.add(localeMessage.getMessage("deviceVoucher.org"));
            titleList.add(localeMessage.getMessage("deviceVoucher.Credentials"));
            titleList.add(localeMessage.getMessage("deviceVoucher.CredentialName"));
            titleList.add(localeMessage.getMessage("interfaceManager.ErrorDetails"));
            List<List<Object>> repeatVoList = new ArrayList<>();
            for (List<Object> list : excelPojo.getRepeatVoList()) {
                List<Object> newList = new ArrayList<>();
                newList.add(list.get(0));
                newList.add(list.get(1));
                newList.add(list.get(2));
                newList.add(list.get(21));
                repeatVoList.add(newList);
            }
            excelFile(res, titleList, repeatVoList, "fileTemplate/template.xlsx", 0);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }


    private void excelFile(HttpServletResponse response, List<String> title, List<List<Object>> list, String
            filename, int flag) throws IOException {
        response.setContentType("application/vnd.ms-excel;charset=UTF-8");
        response.setHeader("Content-disposition", "attachment;filename=Voucher.xlsx");
        OutputStream os = response.getOutputStream();
        File file = null;
        try {
            file = ResourceUtils.getFile(ResourceUtils.CLASSPATH_URL_PREFIX + filename);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] Voucher.xlsx  Error={}", e.getMessage());
        }
        if (file == null) {
            String path = System.getProperty("user.dir") + File.separator + filename;
            file = new File(path);
        }
        InputStream is = new FileInputStream(file);
        Workbook book = new XSSFWorkbook(is);
        if (flag == 0) {
            ExcelUtils.writeDataToWorkbook(title, list, book, 0);
        } else {
            ExcelUtils.devWriteDataToWorkbook(title, list, book, 0);
        }

        ExcelUtils.writeWorkbookToOutputStream(book, os);
    }

}
