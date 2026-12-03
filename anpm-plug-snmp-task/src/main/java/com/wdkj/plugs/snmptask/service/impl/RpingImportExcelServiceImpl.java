package com.wdkj.plugs.snmptask.service.impl;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.impl.OrgQueryServiceImpl;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.model.bo.RpingQuery;
import com.wdkj.plugs.model.po.RpingTask;
import com.wdkj.plugs.model.po.RpingTaskImportDataRecordPO;
import com.wdkj.plugs.model.po.SysDialConfigImportDataRecordPO;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.vo.VRingCmd;
import com.wdkj.plugs.model.vo.VRpingExcel;
import com.wdkj.plugs.model.vo.VSysGetherVo;
import com.wdkj.plugs.snmptask.dao.IRpingTaskDao;
import com.wdkj.plugs.snmptask.service.IRpingImportExcelService;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.RpingTaskStatusEnum;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.ip.IPCheckUtil;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.language.LanguageUnits;
import com.wdkj.plugs.utils.string.StringUtils;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.ResourceUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
/*import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;*/
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * description:rping任务
 **/

@Service
@Transactional(rollbackFor = Exception.class)
public class RpingImportExcelServiceImpl implements IRpingImportExcelService {

	@Autowired
    private IRpingTaskDao rpingTaskDao;
    @Autowired
    private LocaleMessage localeMessage;

    @Resource
    OrgQueryServiceImpl orgQueryService;

    @Resource
    RpingTaskServiceImpl rpingTaskService;

    private static Logger logger = LoggerFactory.getLogger(RpingImportExcelServiceImpl.class);

    public static final int FIGURE_10 = 10;

    public static final int FIGURE_100 = 100;

    public static final int FIGURE_1000 = 1000;

    public static final int FIGURE_10000 = 10000;

    public static final String FILE_TEMPLATE_DOWM = "fileTemplate/rping.xlsx";

    public static final String FILE_TEMPLATE_DOWM_EN = "fileTemplate/rping_en.xlsx";

    private static final int[] VALID_TIMEOUTS = {1, 2, 3, 4, 5}; //  超时时间配置,单位秒

    public static final int RPING_TASK_MAX_NUM = 50000;

    public static final int  BATCH_SIZE = 1000;

    public static final String IPV4_PATTERN ="^((25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}" +
            "(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)$";

    private static Map<String, JSONObject> frequencyCache = null; //拨测周期

    private Map<String, VRingCmd> cmdMapCache = null; //命令模板

    public static final String NUM_PATTERN ="\\d{4}$";
    /**
     * 初始化命令模板缓存
     */
    private synchronized void initCmdMapCache() {

        cmdMapCache = new ConcurrentHashMap<>();
        RpingQuery query = new RpingQuery();
        query.setFlag(2);
        List<VRingCmd> cmdList = rpingTaskDao.queryRpingCmd(query);

        // 将命令模板存入Map
        for (VRingCmd cmd : cmdList) {
            Integer factoryId = cmd.getFactoryId();
            Integer modelId = cmd.getModelId();

            // 构建key
            String key = buildKey(factoryId, modelId);
            cmdMapCache.put(key, cmd);
        }
    }
    /**
     * 初始化拨测周期缓存
     */
    private void initializeFrequencyCache() {
        List<JSONObject> frequencys = rpingTaskService.getTaskFrequency();
        if (frequencys == null || frequencys.isEmpty()) {
            throw new IllegalStateException("拨测频率配置为空或未初始化");
        }
        frequencyCache = new HashMap<>();
        for (JSONObject jsonObject : frequencys) {
            frequencyCache.put(jsonObject.getString("lable"), jsonObject);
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

    private void downloadExcelImportTemplate(HttpServletResponse response, String filename) {

        try {
            response.setContentType("application/vnd.ms-excel;charset=UTF-8");
            response.setHeader("Content-disposition", "attachment;filename=rping.xlsx");
            OutputStream os = response.getOutputStream();
            Workbook book = getExportExcelWorkbook(filename);
            ExcelUtils.devWriteDataToWorkbook(null, Collections.EMPTY_LIST, book, 0);
            ExcelUtils.writeWorkbookToOutputStream(book, os);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] Error=>", e);
        }
    }

    @Override
    public VRpingExcel readExcel(MultipartFile file, HttpServletRequest request) throws Exception {

        InputStream inputStream = file.getInputStream();
        //解析excel数据
        List<List<Object>> excelList = getExcelList(inputStream);
        //获取表头
        List<Object> title = null;
        Boolean flag = true; //是否是模板导入
        //区分是导出文件导入16、模板导入 10列
        if (excelList.get(0).size()>10){
            flag = false;
        }

        //获取表头、数据
        if (flag) {
            title = excelList.get(1);
            //移除表头
            excelList.remove(0);
            excelList.remove(0);
        }else {
            title = excelList.get(0);
            //移除表头
            excelList.remove(0);
        }

        //补全空数据
        excelList = makeUp(title, excelList);
        User user = Context.getCurrentUser(request);
        List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
        //数据校验与封装
        return verificationAndEncapsulation(title, excelList, orgIds,flag,user);
    }

    /**
     * 获取excel数据
     */
    private List<List<Object>> getExcelList(InputStream inputStream) throws Exception {
            List<List<Object>> excleList = ExcelUtils.readXlsxFirstSheet(inputStream);
            //区分是导出文件导入16、模板导入 10列
            if (excleList.get(0).size()<= 10){
                checkTitleList(excleList.get(1));
            }else if (excleList.get(0).size()== 24){
                checkExportTitleList(excleList.get(0));
            }else {
                //导出数据的导入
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

    private void checkExportTitleList(List<Object> titleList) throws Exception {
        List<String> titleTemplateList = Arrays.asList(
                "任务编码", "机构", "分组", "采集器编码", "采集器", "运维等级",
                "设备名称", "设备ip", "本端地址（IPv4/v6）", "对端地址（IPv4/v6）",
                "拨测频率", "发包数", "包大小(Byte)", "超时时间(秒)", "VPN实例", "状态","","","","","","","",""
        );
        if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
            titleTemplateList = Arrays.asList("Task code","Org","Group","Collector number","Collector",
                    "Level", "Device name","Device ip","Local Address (IPv4/v6)",
                    "Remote Address (IPv4/v6)","Cycle","Packet Count",
                    "Packet Size (Bytes)","Timeout (s)","VPN Instance","Status",
                    "","","","","","","","");
        }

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
            logger.error("GetResource[ClassPathResource] snmpDevInfo.xlsx  Error={}", e.getMessage());
        }
        if (file == null) {
            String path = System.getProperty("user.dir") + File.separator + fileName;
            file = new File(path);
        }
        InputStream is = new FileInputStream(file);
        List<List<Object>> excelTemplate = ExcelUtils.readXlsxFirstSheet(is);
        List<String> title = new ArrayList<>();
        for (Object obj : excelTemplate.get(1)) {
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


    /**
     * excel数量超过5万，则截取
     * 数据验证
     * 验证各个字段的有效性
     * 去除重复的数，重复取最后一条
     * 判断设备的任务数量不能超过限制（数据中包含新增和修改的数据）
     * 注意区分模板导入和导出文件导入
     */
    private VRpingExcel verificationAndEncapsulation(List<Object> title, List<List<Object>> excelList, List<Integer> orgIds, Boolean flag,User user) {
        try {
            title.add(localeMessage.getMessage("deviceDiscover.ErrorMessage"));

            // 初始化缓存ring拨测配置
            initializeFrequencyCache();

            VRpingExcel excelPojo = new VRpingExcel();
            List<List<Object>> repeatVoList = new ArrayList<>();//异常数据
            List<List<Object>> completeList = new ArrayList<>();//正常数据
            List<RpingTask> completeTaskList = new ArrayList<>();//正常数据 completeList对应对象，用于保存时不在验证

            // 用于跟踪重复数据的最后位置
            Map<String, Integer> lastValidIndexMap = new HashMap<>(); // key -> 在completeList中的索引
            // 设备任务数量统计
            Map<String, Integer> deviceTaskCountMap = new HashMap<>(); // key=采集器+设备IP(确定唯一设备), value=当前已有任务数
            // 先查询已有设备任务数量
            preloadDeviceTaskCounts(excelList, deviceTaskCountMap,flag);
            //设备限制任务最大数量
            Integer taskMaxNum = rpingTaskDao.queryDeviceRpingLimitNum();

            //查询已存在数据   采集器+设备IP+本端地址+对端地址进行唯一性校验
            Map<String, RpingTask> existingTasksMap = this.queryExistRpingTask(excelList,flag);

            for (int i = 0; i < excelList.size(); i++) {
                List<Object> originalData = excelList.get(i);
                List<Object> currentData = new ArrayList<>(originalData);

                //验证时，设置实体对应的数据，避免保存时重复验证获取减少数据库查询
                RpingTask task = new RpingTask();
                int lineDiff = 3;
                if (!flag){
                    lineDiff = 2;
                }

                // 1、检查数据量限制,直接判断文件中的数据量，不能超过5万
                if (i+1 > RPING_TASK_MAX_NUM) {
                    String limitError = localeMessage.getMessage("rping.exceed.limit");
                    currentData.add(limitError);
                    currentData.add(i + lineDiff);
                    repeatVoList.add(currentData);
                    continue;
                }

                // 2、数据验证
                List<Object> validationResult = checkdata(title, currentData, orgIds,task,flag);

                if (validationResult != null) {
                    // 验证失败，加入错误列表
                    validationResult.add(i + lineDiff);
                    repeatVoList.add(validationResult);
                } else {
                    //3、 验证成功，处理设备任务数量限制，处理重复任务逻辑

                    //判断当前任务是否已存在
                    String taskKey = buildCompositeKey(task);
                    if (existingTasksMap.containsKey(taskKey)) {
                        RpingTask  existingtask = existingTasksMap.get(taskKey);
                        task.setTaskId(existingtask.getTaskId());
                    }

                    // 验证成功，检查设备任务数量限制,新增数据需要验证
                    String deviceIp = task.getDeviceIp();
                    String getherId = String.valueOf(task.getGetherId());
                    if (task.getTaskId() == null){
                        if (deviceIp != null) {
                            int currentTaskCount = Integer.parseInt(String.valueOf(deviceTaskCountMap.getOrDefault(getherId+deviceIp, 0)));
                            if (currentTaskCount >= taskMaxNum) {
                                // 设备任务数量超限
                                String deviceLimitError = localeMessage.getMessage("rping.device.task.limit");
                                currentData.add(deviceLimitError);
                                currentData.add(i + lineDiff);
                                repeatVoList.add(currentData);
                                continue;
                            }
                        }

                    }

                    if (lastValidIndexMap.containsKey(taskKey)) {
                        // 重复数据，标记之前的重复数据
                        int prevIndex = lastValidIndexMap.get(taskKey);

                     /*   List<Object> prevData = completeList.get(prevIndex);

                        // 添加重复标记到之前的数据
                        String dupMsg = localeMessage.getMessage("rping.duplicate");
                        prevData.add(dupMsg);
                        prevData.add(i + lineDiff);

                        // 将之前的数据移到错误列表
                        repeatVoList.add(prevData);*/
                        completeList.remove(prevIndex);
                        completeTaskList.remove(prevIndex);

                        // 添加当前数据（最后一条）
                        completeList.add(currentData);
                        completeTaskList.add(task);
                        lastValidIndexMap.put(taskKey, completeList.size() - 1);

                        // 更新其他数据的索引
                        for (Map.Entry<String, Integer> entry : lastValidIndexMap.entrySet()) {
                            if (entry.getValue() >= prevIndex && !entry.getKey().equals(taskKey)) {
                                lastValidIndexMap.put(entry.getKey(), entry.getValue() - 1);
                            }
                        }
                    } else {
                         // 新数据
                        completeList.add(currentData);
                        task.setCreatorId(user.getId());
                        completeTaskList.add(task);
                        lastValidIndexMap.put(taskKey, completeList.size() - 1);
                        if (task.getTaskId() == null){
                            // 设备任务数量未超限，更新任务数量
                            int currentTaskCount = Integer.parseInt(String.valueOf(deviceTaskCountMap.getOrDefault(getherId+deviceIp, 0)));
                            deviceTaskCountMap.put(getherId+deviceIp, currentTaskCount + 1);
                        }
                    }
                }
            }

            // 设置结果
            excelPojo.setExcleList(completeTaskList);
            excelPojo.setRepeatVoList(repeatVoList);

            // 添加统计信息
                String stats = String.format("共%d条数据，处理%d条有效数据，%d条标记错误（包含%d条超限数据）",
                        excelList.size(), completeTaskList.size(), repeatVoList.size(),
                        Math.max(0, excelList.size() - RPING_TASK_MAX_NUM));
                logger.info("rping任务导入情况：{}", stats);

            RpingTaskImportDataRecordPO dataRecord = this.save(RpingTaskImportDataRecordPO.create(excelPojo));

            excelPojo.setRecordId(dataRecord.getId());

            return excelPojo;

        } catch (Exception e) {
            throw e;
        }
    }

    /**
     * 预加载设备已有任务数量
     */
    private void preloadDeviceTaskCounts(List<List<Object>> excelList, Map<String, Integer> deviceTaskCountMap, Boolean flag) {
        try {

            // 提取所有唯一的设备IP
            Set<String> deviceIps = new HashSet<>();
            for (List<Object> data : excelList) {

                Object shortDeviceIpObj = null;
                String shortDeviceIp = null;
                //根据flag判断取值

                if (flag){
                    shortDeviceIpObj = data.get(2);
                }else {
                    shortDeviceIpObj = data.get(7);
                }

                if (!Objects.isNull(shortDeviceIpObj)) {
                    String deviceIp = String.valueOf(shortDeviceIpObj);
                    if (IPCheckUtil.isCorrectIp(deviceIp)) {
                        shortDeviceIp = IpVerify.getShortIPv6(deviceIp);
                    }
                }
                if (shortDeviceIp != null) {
                    deviceIps.add(shortDeviceIp);
                }
            }
            if (!deviceIps.isEmpty()) {
                // 批量查询数据库中已有任务数量
                List<Map<String, Integer>> existingCounts = rpingTaskDao.queryDeviceRpingNumByIps( new ArrayList<>(deviceIps));
                if (existingCounts != null) {
                    for (Map<String, Integer> countMap : existingCounts) {
                        deviceTaskCountMap.put(String.valueOf(countMap.get("deviceip")), countMap.get("num"));
                    }
                }
                logger.info("预加载 {} 个设备的任务数量", deviceIps.size());
            }
        } catch (Exception e) {
            logger.error("预加载设备任务数量失败", e);
        }
    }


    public List<Object> checkdata(List<Object> title, List<Object> data,
                                  List<Integer> orgIds,RpingTask rpingTask,Boolean flag) {

        String errorMsg = "";
        //机构
        String orgName = checkOrg(rpingTask, data, orgIds,flag);
        if (StringUtils.isNotEmpty(orgName)) {
            errorMsg = orgName + "；" + errorMsg;
        }

        //采集器编号
        String getherCode = checkGetherCode(rpingTask, data,flag);
        if (StringUtils.isNotEmpty(getherCode)) {
            errorMsg = getherCode + "；" + errorMsg;
        }

        //设备IP
        String deviceIp = checkDeviceIp(rpingTask, data,flag);
        if (StringUtils.isNotEmpty(deviceIp)) {
            errorMsg = deviceIp + "；" + errorMsg;
        }

        //本端地址
        String localIp = checkLocalIp(rpingTask, data,flag);
        if (StringUtils.isNotEmpty(localIp)) {
            errorMsg = localIp + "；" + errorMsg;
        }

        //对端地址
        String peerIp = checkPeerIp(rpingTask, data,flag);
        if (StringUtils.isNotEmpty(peerIp)) {
            errorMsg = peerIp + "；" + errorMsg;
        }

       /* //本对端不能相同
        if (StringUtils.isNotEmpty(rpingTask.getLocalIp()) &&StringUtils.isNotEmpty(rpingTask.getPeerIp())&&rpingTask.getLocalIp().equals(rpingTask.getPeerIp())) {
            errorMsg = localeMessage.getMessage("rping.lpIp") + "；" + errorMsg;
        }*/

        //拨测周期、拨测次数、包大小在枚举内
        String dialParam = checkDialParam(rpingTask, data,flag);
        if (StringUtils.isNotEmpty(dialParam)) {
            errorMsg = dialParam + "；" + errorMsg;
        }

        //超时时间在范围内
        String timeout = checkTimeout(rpingTask, data,flag);
        if (StringUtils.isNotEmpty(timeout)) {
            errorMsg = timeout + "；" + errorMsg;
        }

        //VPN验证长度
        String vpn = checkVpn(rpingTask, data,flag);
        if (StringUtils.isNotEmpty(vpn)) {
            errorMsg = vpn + "；" + errorMsg;
        }

        if (StringUtils.isNotEmpty(errorMsg)) {
            data.add(errorMsg);
            return data;
        }

        return null;
    }

    /**
     * 检查机构并赋值
     *
     * @param rpingTask
     * @param list
     * @param orgIds
     * @return
     */
    private String checkOrg(RpingTask rpingTask, List<Object> list, List<Integer> orgIds,Boolean flag) {
        Object orgName =  "";
        if (flag) {
            orgName = list.get(0);
        }else {
            orgName = list.get(1);
        }

        if (Objects.isNull(orgName)) {
            return localeMessage.getMessage("rping.orgId.empty");
        }
        List<Org> orgList = rpingTaskDao.queryOrgByName(String.valueOf(orgName), orgIds);
        if (orgList == null || orgList.size() == 0) {
            return localeMessage.getMessage("deviceDiscover.ODNE");
        }
        rpingTask.setOrgId(orgList.get(0).getId());
        return "";
    }

    /**
     * 检查采集器编号并赋值
     *
     * @param rpingTask
     * @param list
     * @return
     */
    private String checkGetherCode(RpingTask rpingTask, List<Object> list,Boolean flag) {

        Object getherCode =  "";
        if (flag) {
            getherCode = list.get(1);
        }else {
            getherCode = list.get(3);
        }

        if (Objects.isNull(getherCode)) {
            return localeMessage.getMessage("rping.getherId.empty");
        }
        // 用设备数据的机构Id
        VSysGetherVo gether = rpingTaskDao.queryGetherByCodeOrg(String.valueOf(getherCode), rpingTask.getOrgId());
        if (gether == null) {
            return localeMessage.getMessage("deviceDiscover.TCNDNE");
        }
        rpingTask.setGetherId(gether.getId());
        return "";
    }

    /**
     * 检查设备IP并赋值
     *
     * @param rpingTask
     * @param list
     * @return
     */
    private String checkDeviceIp(RpingTask rpingTask,  List<Object> list,Boolean flag) {

        Object getherCode =  "";
        Object deviceIp =  "";

        if (flag) {
            getherCode = list.get(1);
            deviceIp = list.get(2);
        }else {
            getherCode = list.get(3);
            deviceIp = list.get(7);
        }

        if (Objects.isNull(deviceIp) || "".equals(deviceIp)) {
            return localeMessage.getMessage("deviceDiscover.deviceIp.empty");
        }
        if (!IPCheckUtil.isCorrectIp(String.valueOf(deviceIp))) {
            return localeMessage.getMessage("deviceDiscover.PETCDI");
        }
        // 用简写来判断重复
        String shortDeviceIp = IpVerify.getShortIPv6(String.valueOf(deviceIp));
        if (Objects.isNull(getherCode) || "".equals(getherCode)){
            return localeMessage.getMessage("rping.getherId.empty");
        }

        //采集器+ip
        Device device = rpingTaskDao.queryDeviceByIpGet(String.valueOf(getherCode), rpingTask.getOrgId(),shortDeviceIp);
        if (device == null) {
            return localeMessage.getMessage("rping.device.exists");
        }
        //采集器+ip+机构
       /*  device = rpingTaskDao.queryDeviceByIpOrg(String.valueOf(getherCode), rpingTask.getOrgId(),shortDeviceIp);
        if (device == null) {
            return localeMessage.getMessage("rping.org.exists");
        }*/

        rpingTask.setDeviceIp(shortDeviceIp);
        rpingTask.setDeviceId(device.getId());
        rpingTask.setModelId(device.getModelId());
        rpingTask.setFactoryId(device.getFactory());

        return "";
    }

    /**
     * 校验拨测周期大小发包数量
     */
    private String checkDialParam(RpingTask rpingTask, List<Object> data,Boolean flag) {


        Object dialInterval =  "";
        Object packetNumObj =  "";
        Object packetSizeObj =  "";

        if (flag) {
            dialInterval = data.get(5);
            packetNumObj = data.get(6);
            packetSizeObj = data.get(7);
        }else {
            dialInterval = data.get(10);
            packetNumObj = data.get(11);
            packetSizeObj = data.get(12);
        }


        // 拨测周期
        if (Objects.isNull(dialInterval) || "".equals(dialInterval)) {
            return localeMessage.getMessage("rping.dialInterval.empty");
        }
        JSONObject config = frequencyCache.get(String.valueOf(dialInterval));
        if (config == null) {
            return localeMessage.getMessage("rping.dialInterval.invalid");
        }

        //发包数
        if (Objects.isNull(packetNumObj) || "".equals(packetNumObj)) {
            return localeMessage.getMessage("rping.packetNum.empty");
        }
        //判断是否是数字
        if (!StringUtils.isNumeric(String.valueOf(packetNumObj))) {
            return localeMessage.getMessage("rping.packetNum.invalid");
        }

        Integer packetNum = Integer.parseInt(String.valueOf(packetNumObj));

        //包大小
        if (Objects.isNull(packetSizeObj)|| "".equals(packetSizeObj)) {
            return localeMessage.getMessage("rping.packetSize.empty");
        }
        Integer packetSize = 0;
        if ("默认".equals(String.valueOf(packetSizeObj))||"default".equals(String.valueOf(packetSizeObj))){
            packetSize = -1;
        }else {
            if (!StringUtils.isNumeric(String.valueOf(packetSizeObj))) {
                return localeMessage.getMessage("rping.packetSize.invalid");
            }
            packetSize = Integer.parseInt(String.valueOf(packetSizeObj));
        }

        // 验证拨测次数和包大小是否咋范围内
        JSONObject option = config.getJSONObject("option");
        if (option != null) {

            // 验证拨测次数
            if (packetNum != null) {
                JSONArray validNums = option.getJSONArray("num");
                if (!containsValue(validNums, packetNum)) {
                    return localeMessage.getMessage("rping.packetNum.invalid");
                }
            }

            // 验证包大小
            if (packetSize != null) {
                JSONArray validSizes = option.getJSONArray("size");
                if (!containsValue(validSizes, packetSize)) {
                    return localeMessage.getMessage("rping.packetSize.invalid");
                }
            }
        }

        // 设置拨测周期
        rpingTask.setDialInterval(config.getInteger("value"));
        rpingTask.setPacketNum(packetNum);
        rpingTask.setPacketSize(packetSize);
        return "";
    }

    public String checkTimeout(RpingTask rpingTask, List<Object> data,Boolean flag) {

        Object timeoutObj =  "";
        if (flag) {
            timeoutObj = data.get(8);
        }else {
            timeoutObj = data.get(13);
        }

        if (Objects.isNull(timeoutObj) || "".equals(timeoutObj)) {
            return localeMessage.getMessage("rping.timeout.empty");
        }

        if (!StringUtils.isNumeric(String.valueOf(timeoutObj))) {
            return localeMessage.getMessage("rping.timeout.invalid");
        }

        Integer timeout = Integer.parseInt(String.valueOf(timeoutObj));
        boolean isValid = false;
        for (int validValue : VALID_TIMEOUTS) {
            if (timeout == validValue) {
                isValid = true;
                break;
            }
        }

        if (!isValid) {
            return localeMessage.getMessage("rping.timeout.invalid");
        }
        rpingTask.setTimeout(timeout);
        return "";
    }



    private String checkLocalIp(RpingTask rpingTask,  List<Object> list,Boolean flag) {

        Object localIpObj =  "";
        if (flag) {
            localIpObj = list.get(3);
        }else {
            localIpObj = list.get(8);
        }

        if (Objects.isNull(localIpObj) || "".equals(localIpObj)) {
            return localeMessage.getMessage("rping.localIp.empty");
        }
        String localIp = String.valueOf(localIpObj);
        if (!IPCheckUtil.isCorrectIp(localIp)) {
            return localeMessage.getMessage("rping.localIp.invalid");
        }

        rpingTask.setLocalIp(IpVerify.getShortIPv6(localIp));
        rpingTask.setShowLocalIp(localIp);
        return "";
    }

    private String checkPeerIp(RpingTask rpingTask,  List<Object> list,Boolean flag) {

        Object peerIpObj =  "";
        if (flag) {
            peerIpObj = list.get(4);
        }else {
            peerIpObj = list.get(9);
        }
        if (Objects.isNull(peerIpObj) || "".equals(peerIpObj)) {
            return localeMessage.getMessage("rping.peerIp.empty");
        }
        String peerIp = String.valueOf(peerIpObj);
        if (!IPCheckUtil.isCorrectIp(peerIp)) {
            return localeMessage.getMessage("rping.peerIp.invalid");
        }

        rpingTask.setPeerIp(IpVerify.getShortIPv6(peerIp));
        rpingTask.setShowPeerIp(peerIp);
        return "";
    }

    private String checkVpn(RpingTask rpingTask,  List<Object> list,Boolean flag) {

        Object vpnObj =  "";
        if (flag) {
            vpnObj = list.get(9);
        }else {
            vpnObj = list.get(14);
        }
        if (!Objects.isNull(vpnObj) && !"".equals(vpnObj)) {
            //长度限制 50字符
            if (vpnObj.toString().length() > 50) {
                return localeMessage.getMessage("rping.vpn.tooLong");
            }
            rpingTask.setVpnInstance(vpnObj.toString());
        }
        return "";
    }

    private boolean containsValue(JSONArray array, Integer value) {
        for (int i = 0; i < array.size(); i++) {
            if (array.getInteger(i).equals(value)) {
                return true;
            }
        }
        return false;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void excelSave(List<RpingTask> taskList, HttpServletRequest request, User user) throws Exception {

        //判断数据是否已存在，则更新，否则插入
        List<RpingTask> tasksToInsert = new ArrayList<>();
        List<RpingTask> tasksToUpdate = new ArrayList<>();

        // 1. 分类处理
        for (RpingTask excelTask : taskList) {
            if (excelTask.getTaskId()!= null) {
                tasksToUpdate.add(excelTask);
            } else {
                tasksToInsert.add(excelTask);
            }
        }

        // 2. 批量执行数据库操作
        initCmdMapCache();

        try {
            if (!tasksToInsert.isEmpty()) {

                batchInsertTasks(tasksToInsert);
            }

            if (!tasksToUpdate.isEmpty()) {
                batchUpdateTasks(tasksToUpdate);
            }
            logger.info("导入成功,新增{}条，更新{}条", tasksToInsert.size(), tasksToUpdate.size());
        } catch (Exception e) {
            logger.error("批量导入失败", e);
        }

    }

    @Override
    public RpingTaskImportDataRecordPO save(RpingTaskImportDataRecordPO rpingTaskImportDataRecordPO) {
        try {
            rpingTaskDao.insert(rpingTaskImportDataRecordPO);
        } catch (Exception e) {
            logger.warn("保存导入记录报错, error->", e);
        }
        return rpingTaskImportDataRecordPO;
    }

    @Override
    public RpingTaskImportDataRecordPO getById(Integer id) {
        try {
            return rpingTaskDao.selectByPrimaryKey(id);
        }catch (Exception e){
            logger.warn("查询导入记录报错, error->", e);
        }
        return null;
    }

    @Override
    public void delete(Integer id) {
        if (Objects.isNull(id)) {
            return;
        }
        try {
            rpingTaskDao.deleteByPrimaryKey(Lists.newArrayList(id));
        }catch (Exception e){
            logger.warn("删除导入记录报错, error->", e);
        }
    }

    /**
     * 获取cmd命令参数
     */
    void getCmdParam(RpingTask task){
        RpingQuery rpingQuery = new RpingQuery();
        rpingQuery.setFactoryId(task.getFactoryId());
        rpingQuery.setModelId(task.getModelId());
        String cmdParam = "";

        VRingCmd cmd = cmdMapCache.get(buildKey(task.getFactoryId(),task.getModelId()));
        if (cmd == null){
            cmd  = cmdMapCache.get(buildKey(task.getFactoryId(),0));
        }
        if (cmd == null){
            cmd  = cmdMapCache.get(buildKey(0,0));
        }
        if (cmd != null) {
            String srcIp = task.getLocalIp();
            String destIp = task.getPeerIp();
            String pingCount = String.valueOf(task.getPacketNum());
            String packSize = task.getPacketSize() != -1 ? cmd.getPacketSizeArg()+" "+task.getPacketSize(): "";
            String timeOut = String.valueOf(task.getTimeout()*cmd.getTimeRate());
            String vpnArg = task.getVpnInstance() != null ? cmd.getVpnArg()+" "+task.getVpnInstance():"";

             if(destIp.matches(IPV4_PATTERN)){
                 cmdParam = cmd.getIpv4Cmd();
             }else {
                 cmdParam = cmd.getIpv6Cmd();
             }
            cmdParam  = cmdParam.replace("#src_ip", srcIp)
                    .replace("#ping_count", pingCount)
                    .replace("#pack_size", packSize)
                    .replace("#time_out", timeOut)
                    .replace("#vpn_arg", vpnArg)
                    .replace("#dest_ip", destIp);
             task.setCmdParam(cmdParam);
             task.setRsFormat(cmd.getRsFormat());
        }

    }

    private String buildKey(Integer factoryId, Integer modelId) {
        return (factoryId != null ? factoryId : 0) + ":" +
                (modelId != null ? modelId : 0);
    }

    /**
     * 批量插入
     */
    private void batchInsertTasks(List<RpingTask> tasks) {
        if (tasks.isEmpty()) {
            return;
        }
        // 批量生成任务编码
        this.generateTaskCodes(tasks);
        //处理其他参数
        tasks.forEach(task -> {
                //处理cmd命令参数
                this.getCmdParam(task);
                task.setTaskState(RpingTaskStatusEnum.ENABLE.code());
                task.setCreateTime(LocalDateTime.now());
        });
        // 分批插入
        for (int i = 0; i < tasks.size(); i += BATCH_SIZE) {
            int end = Math.min(i + BATCH_SIZE, tasks.size());
            List<RpingTask> batch = tasks.subList(i, end);
            rpingTaskDao.batchInsertRpingTask(batch);
        }
    }

    public void generateTaskCodes(List<RpingTask> tasks) {
        if (tasks == null || tasks.isEmpty()) {
            return;
        }
        // 只查询一次数据库
        String  maxCode = rpingTaskDao.queryMaxId();
        Integer maxId = null;
        if (maxCode != null && !maxCode.isEmpty()) {
            // 找到最后一个非数字字符后的所有数字
            Pattern pattern = Pattern.compile(NUM_PATTERN);
            Matcher matcher = pattern.matcher(maxCode);
            if (matcher.find()) {
                String numberStr = matcher.group();
                // 直接转换为整数，会自动去掉前导0
                maxId = Integer.parseInt(numberStr);
            }
        }
        if (maxId == null) {
            maxId = 0;
        }
        String yearMonthDay = DateUtil.formatTime(new Date(), "yyyyMMdd");
        // 为每个任务生成编码
        for (RpingTask task : tasks) {
                String code = "";
                    maxId ++;
                    if (maxId < FIGURE_10) {
                        code = "000" + maxId;
                    } else if (maxId < FIGURE_100) {
                        code = "00" + maxId;
                    } else if (maxId < FIGURE_1000) {
                        code = "0" + maxId;
                    } else if (maxId < FIGURE_10000) {
                        code = "" + maxId;
                    } else {
                        code = "" + maxId;
                    }
                task.setTaskCode("RP"+yearMonthDay + code);
        }
    }

    /**
     * 批量更新
     */
    private void batchUpdateTasks(List<RpingTask> tasks) {
        if (tasks.isEmpty()) {
            return;
        }

        tasks.forEach(task -> {
            //处理cmd命令参数
            this.getCmdParam(task);
        });
        // 分批更新
        for (int i = 0; i < tasks.size(); i += BATCH_SIZE) {
            int end = Math.min(i + BATCH_SIZE, tasks.size());
            List<RpingTask> batch = tasks.subList(i, end);
            rpingTaskDao.batchUpdateRpingTask(batch);
        }
    }

    /**
     * 分批查询已存在的任务
     * 采集器+设备IP+本端地址+对端地址作为复合条件
     */
    private Map<String, RpingTask> queryExistRpingTask(List<List<Object>> tasks,Boolean flag) {
        Map<String, RpingTask> existingTasksMap = new HashMap<>();

        if (tasks == null || tasks.isEmpty()) {
            return existingTasksMap;
        }

        // 分批大小，可根据实际情况调整
        int batchSize = 1000;
        int totalBatches = (int) Math.ceil((double) tasks.size() / batchSize);

        for (int batchIndex = 0; batchIndex < totalBatches; batchIndex++) {
            // 计算当前批次的范围
            int fromIndex = batchIndex * batchSize;
            int toIndex = Math.min(fromIndex + batchSize, tasks.size());
            List<List<Object>> batchTasks = tasks.subList(fromIndex, toIndex);

            // 查询当前批次中已存在的任务
            Map<String, RpingTask> batchResult = queryExistingTasksForBatch(batchTasks,flag);

            // 合并到总结果中
            existingTasksMap.putAll(batchResult);

            // 添加日志，监控查询进度
            logger.debug("已查询批次: {}/{}，本批次大小: {}，累计找到: {}个已存在任务",batchIndex + 1, totalBatches, batchTasks.size(), existingTasksMap.size());
        }

        logger.info("分批查询完成，共{}条数据，分{}批查询，找到{}个已存在任务",
                tasks.size(), totalBatches, existingTasksMap.size());

        return existingTasksMap;
    }

    /**
     * 查询单个批次中已存在的任务
     */
    private Map<String, RpingTask> queryExistingTasksForBatch(List<List<Object>> batchTasks,Boolean flag) {
        if (batchTasks.isEmpty()) {
            return new HashMap<>();
        }

        // 提取查询条件
        List<String> getherCodes = new ArrayList<>(batchTasks.size());
        List<String> deviceIps = new ArrayList<>(batchTasks.size());
        List<String> localIps = new ArrayList<>(batchTasks.size());
        List<String> peerIps = new ArrayList<>(batchTasks.size());

        // 构建查询条件

        for (List<Object> task : batchTasks) {
           Object getherCodeObj =  "";
           Object deviceIpObj =  "";
           Object localIpObj =  "";
           Object peerIpObj =  "";
            if (flag) {
                getherCodeObj = task.get(1);
                deviceIpObj = task.get(2);
                localIpObj = task.get(3);
                peerIpObj = task.get(4);
            }else {
                getherCodeObj = task.get(3);
                deviceIpObj = task.get(7);
                localIpObj = task.get(8);
                peerIpObj = task.get(9);
            }

            if (!Objects.isNull(getherCodeObj)) {
                getherCodes.add(String.valueOf(getherCodeObj));
            }else {
                getherCodes.add(null);
            }

            if (!Objects.isNull(deviceIpObj)&& IPCheckUtil.isCorrectIp(String.valueOf(deviceIpObj))) {
                deviceIps.add(IpVerify.getShortIPv6(String.valueOf(deviceIpObj)));
            }else {
                deviceIps.add(null);
            }

            if (!Objects.isNull(localIpObj)&&IPCheckUtil.isCorrectIp(String.valueOf(localIpObj))) {
                localIps.add(IpVerify.getShortIPv6(String.valueOf(localIpObj)));
            }else {
                localIps.add(null);
            }

            if (!Objects.isNull(peerIpObj)&&IPCheckUtil.isCorrectIp(String.valueOf(peerIpObj))) {
                peerIps.add(IpVerify.getShortIPv6(String.valueOf(peerIpObj)));
            }else {
                peerIps.add(null);
            }
        }

        // 执行批量查询
        List<RpingTask> existingList = rpingTaskDao.queryRpByCon(getherCodes, deviceIps, localIps, peerIps);

        // 转换为Map，key为复合键
        Map<String, RpingTask> result = new HashMap<>();
        for (RpingTask task : existingList) {
            String key = buildCompositeKey(task);
            result.put(key, task);
        }

        return result;
    }


    /**
     * 构建复合键：机构ID+采集器id+设备Id+本端地址+对端地址
     */
    private String buildCompositeKey(RpingTask task) {
        return String.format("%s|%s|%s|%s",
                task.getGetherId(),
                task.getDeviceId(),
                task.getLocalIp(),
                task.getPeerIp()
        );
    }


    /*public String getTaskCode(RpingTask rpingTask) {
        String taskCode = "";
        do {
            String yearMonthDay = DateUtil.formatTime(new Date(), "yyyyMMdd");
            Integer maxId = rpingTaskDao.queryMaxId();
            String code = "";
            if (maxId == null) {
                code = "0001";
            } else {
                maxId = maxId + 1;
                if (maxId < FIGURE_10) {
                    code = "000" + maxId;
                } else if (maxId < FIGURE_100) {
                    code = "00" + maxId;
                } else if (maxId < FIGURE_1000) {
                    code = "0" + maxId;
                } else if (maxId < FIGURE_10000) {
                    code = "" + maxId;
                } else {
                    code = "" + maxId;
                }
            }
            taskCode ="RP"+yearMonthDay + code;
            int exists = rpingTaskDao.queryTaskCodeIsExists(taskCode);
            if (exists <= 0) {
                break;
            }
            logger.error("生成rping编码:{},重复,重新生成", taskCode);
            try {
                Thread.sleep(1000);
            } catch (Exception e) {
                logger.error("生成rping编码，休眠1秒");
            }
        } while (true);
        return taskCode;
    }*/



    public Workbook getExportExcelWorkbook(String excelPath) {
        String excelExportPath = excelPath;
        Workbook book = null;
        File file = null;
        try {
            file = ResourceUtils.getFile(ResourceUtils.CLASSPATH_URL_PREFIX + excelExportPath);
        } catch (Exception e) {
//            logger.error("GetResource[ClassPathResource]  {}  Error={}", excelExportPath, e.getMessage());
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

}
