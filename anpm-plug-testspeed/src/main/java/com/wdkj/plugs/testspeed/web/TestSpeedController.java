package com.wdkj.plugs.testspeed.web;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.annotate.BusinessLocaleHandle;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IUserQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.groups.ValidationOrder;
import com.wdkj.plugs.model.po.DialTestData;
import com.wdkj.plugs.model.po.TestspeedRecord;
import com.wdkj.plugs.model.po.TestspeedRules;
import com.wdkj.plugs.model.po.TestspeedServer;
import com.wdkj.plugs.model.to.DialTestResult;
import com.wdkj.plugs.model.to.ReachableData;
import com.wdkj.plugs.model.to.ReachableDialTargetInfo;
import com.wdkj.plugs.model.vo.TestSpeedServerConfigureVo;
import com.wdkj.plugs.model.vo.TestspeedServerUsableTimeVo;
import com.wdkj.plugs.testspeed.dao.TestSpeedServerDao;
import com.wdkj.plugs.testspeed.service.ITestSpeedService;
import com.wdkj.plugs.utils.cache.CacheUtil;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.ip.IPPoolUtil;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.json.JsonUtils;




import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_1;
import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_2;

/**
 * @ClassName TestSpeedController
 * @Description TODO
 * @Author Mr.zhang
 * @Date 2021/8/3 15:10
 */
@RestController
@RequestMapping("/testSpeed")

public class TestSpeedController extends MController {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(TestSpeedController.class);

    @Autowired
    private ITestSpeedService testSpeedService;

    @Value("${server.address:127.0.0.1}")
    private String serverAddress;
    @Value("${server.port:2021}")
    private String serverPorts;
    @Value("${spring.kafka.testSpeedPort:2019}")
    private String testSpeedPort;
    @Value("${spring.kafka.testSpeedIp:0.0.0.0}")
    private String testSpeedIp;

    @Value("${spring.kafka.topic.sendDialName:sendDialTopic}")
    private String topic;

    @Value("${anpm.service.testserverip:https://127.0.0.1:2021}")
    private String testserverip;

    @Resource
    private RestTemplate restTemplate;
    @Autowired
    private TestSpeedServerDao testSpeedServerDao;

    @Autowired
    private IUserQueryService userQueryService;

    /**
     * 测速记录
     *
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2021/8/3
     */
    @PostMapping("/recordPage")
//	
    
    
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.SPEED_TEST)
    public Result<?> recordPage(HttpServletRequest request, String startTime, String endTime, Integer speedType, Integer terminalType,
                                Integer orgId, String datas, @RequestParam(required = false, defaultValue = "1") Integer pageNo,
                                @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        try {
//			User user = Context.getCurrentUser(request);
            HttpSession session = request.getSession();
            String tokenId = request.getHeader("tokenId");
            User user = (User) session.getAttribute(tokenId);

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
//				} else if (Role.AUTH_PERM_ORG == roleRange) {
//					orgIds = new ArrayList<>();
//					orgIds.add(user.getOrgId());
                } else {
                    creatorId = user.getId();
                }
            }
            PageList<TestspeedRecord> record = testSpeedService.getPage(orgIds, creatorId, startTime, endTime,
                    speedType, terminalType, orgId, datas, pageNo, pageSize);
            return new Result(MessageEnum.SUCCESS, super.toMyPage(record, new ArrayList<>(record), pageSize));
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
        }
        return new Result(MessageEnum.FAIL);
    }


    @PostMapping("/recordPageNologin")
//	
    
    
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.SPEED_TEST)
    public Result<?> recordPageNologin(HttpServletRequest request, String startTime, String endTime, Integer speedType, Integer terminalType,
                                       Integer orgId, String datas, @RequestParam(required = false, defaultValue = "1") Integer pageNo,
                                       @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        try {
//			User user = Context.getCurrentUser(request);
//            HttpSession session = request.getSession();
//            String tokenId = request.getHeader("tokenId");
//            User user = (User) session.getAttribute(tokenId);
            User user = userQueryService.findByUserId(1);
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
//				} else if (Role.AUTH_PERM_ORG == roleRange) {
//					orgIds = new ArrayList<>();
//					orgIds.add(user.getOrgId());
                } else {
                    creatorId = user.getId();
                }
            }
            PageList<TestspeedRecord> record = testSpeedService.getPage(orgIds, creatorId, startTime, endTime,
                    speedType, terminalType, orgId, datas, pageNo, pageSize);
            return new Result(MessageEnum.SUCCESS, super.toMyPage(record, new ArrayList<>(record), pageSize));
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
        }
        return new Result(MessageEnum.FAIL);
    }

    /**
     * 删除
     *
     * @param
     */
    @PostMapping("/delete")
    
//	
    
    public Result<?> delete(HttpServletRequest request, String ids) {
        User user = Context.getCurrentUser(request);

        try {
            ResultCk resultCk = CheckUtil.checkIds(ids);
            if (!resultCk.isSuccess()) {
                return new Result<>(MessageEnum.FAIL, resultCk.getMsg());
            }

            String[] idss = ids.split(",");
            Integer ent = testSpeedService.getByIds(idss);
            if (ent != idss.length)
                return new Result<>(MessageEnum.IS_NOT_EXIST, localeMessage.getMessage("messageServemail.TSDCIDPTA"));
            testSpeedService.delete(idss);
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
            return new Result(MessageEnum.FAIL);
        }
        LogContent data = new LogContent();
        data.setId(ids);
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    /**
     * 新增
     *
     * @param
     */
    @PostMapping("/addRecord")
    
//	
    
    public Result<?> addRecord(HttpServletRequest request, TestspeedRecord record) {
        User user = Context.getCurrentUser(request);
        try {
            record.setOrgId(user.getOrgId());
            record.setCreatorId(user.getId());
            record.setCreateTime(new Date());
            record.setTerminalType(1);
            testSpeedService.addRecord(record);

        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
            return new Result(MessageEnum.FAIL);
        }
        LogContent data = new LogContent();
        data.setId(record.getId() != null ? String.valueOf(record.getId()) : "");
        data.setName(record.getServerName());
        return new Result(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    /**
     * 新增
     *
     * @param
     */
    @PostMapping("/addRecordNologin")
    
//	
    
    public Result<?> addRecordNologin(HttpServletRequest request, TestspeedRecord record) {
        User user = userQueryService.findByUserId(1);
        try {
            record.setOrgId(user.getOrgId());
            record.setCreatorId(user.getId());
            record.setCreateTime(new Date());
            record.setTerminalType(1);
            testSpeedService.addRecord(record);

        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
            return new Result(MessageEnum.FAIL);
        }
        LogContent data = new LogContent();
        data.setId(record.getId() != null ? String.valueOf(record.getId()) : "");
        data.setName(record.getServerName());
        return new Result(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    /**
     * 获取测速服务器列表
     *
     * @param
     */
    @PostMapping("/findServer")
//	
    
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.SPEED_TEST)
    public Result<?> findServer(HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if (user.getOrgId() == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
        }
        List<TestspeedServer> list = testSpeedService.findServer(null, null);
        return new Result(MessageEnum.SUCCESS, list);
    }

    /**
     * 获取测速服务器列表
     *
     * @param
     */
    @PostMapping("/findServerNologin")
//	
    
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.SPEED_TEST)
    public Result<?> findServerNologin(HttpServletRequest request) {
        User user = userQueryService.findByUserId(1);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if (user.getOrgId() == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
        }
        List<TestspeedServer> list = testSpeedService.findServer(null, null);
        return new Result(MessageEnum.SUCCESS, list);
    }

    /**
     * 获取测速定时规则
     *
     * @param
     */
    @PostMapping("/getRules")
    
    public Result<?> getRules(HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        Integer creatorId = user.getId();
        Map<String, Object> rules = testSpeedService.findRulesByUserId(creatorId);
        return new Result(MessageEnum.SUCCESS, rules);
    }

    @PostMapping("/getRulesNologin")
    
    public Result<?> getRulesNologin(HttpServletRequest request) {
        User user = userQueryService.findByUserId(1);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        Integer creatorId = user.getId();
        Map<String, Object> rules = testSpeedService.findRulesByUserId(creatorId);
        return new Result(MessageEnum.SUCCESS, rules);
    }

    /**
     * 新增定时规则
     *
     * @param
     */
    @PostMapping("/addRules")
//	
    
    
    public Result<?> addRules(HttpServletRequest request, @Validated({ValidationOrder.class}) @ModelAttribute TestspeedRules rules) {


        //数据校验
        Result<?> result = valitedData(rules);
        if (result != null) {
            return result;
        }

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        Integer creatorId = user.getId();
        rules.setCreatorId(creatorId);
        rules.setCreateTime(new Date());
        // web端测速计划
        rules.setTerminalType(1);
        rules.setDelFlag(0);
        testSpeedService.addRules(rules);
        LogContent data = new LogContent();
        data.setId(rules.getId() != null ? String.valueOf(rules.getId()) : "");
        return new Result(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @PostMapping("/addRulesNologin")
//	
    
    
    public Result<?> addRulesNologin(HttpServletRequest request, @Validated({ValidationOrder.class}) @ModelAttribute TestspeedRules rules) {


        //数据校验
        Result<?> result = valitedData(rules);
        if (result != null) {
            return result;
        }

        User user = userQueryService.findByUserId(1);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        Integer creatorId = user.getId();
        rules.setCreatorId(creatorId);
        rules.setCreateTime(new Date());
        // web端测速计划
        rules.setTerminalType(1);
        rules.setDelFlag(0);
        testSpeedService.addRules(rules);
        LogContent data = new LogContent();
        data.setId(rules.getId() != null ? String.valueOf(rules.getId()) : "");
        return new Result(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    private Result<?> valitedData(TestspeedRules rules) {
//		校验id
//        if (rules.getId() != null) {
//            String[] ids = {String.valueOf(rules.getId())};
//            Integer byIds = testSpeedService.getByIds(ids);
//            if (byIds == 0) {
//                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
//            }
//        }
        int i = testSpeedService.getByServerId(rules.getServerId());
        if (i == 0) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.PETCSTS"));
        }


        if (rules.getStartDate().compareTo(rules.getEndDate()) == 1) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("checkoutReport.TSTCBGTTET"));
        }

        String times = rules.getTestspeedTimes();
        String[] split = times.split(",");
        for (String str : split) {
            boolean mm_hh = DateUtil.isLegalDate(str.length(), str, "HH:mm");
            if (!mm_hh) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.PETCSMT"));
            }
        }

        String period = rules.getPeriod();
        String[] split1 = period.split(",");
        for (String s : split1) {
            boolean matches = s.matches(BaseConstant.POSITIVE);
            if (!matches) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.PETCRP"));
            }

            int i1 = Integer.parseInt(s);
            if (i1 > 7) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.PETCRP"));
            }
        }


        return null;
    }

    /**
     * 获取测速时长字典
     *
     * @param
     */
    @PostMapping("/findDictByType")
    
    
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.SYS_DICT_TEST_SPEED)
    public Result<?> findDictByType(String type) {
        List<Map<String, Object>> list = testSpeedService.findDictByType(type);
        return new Result(MessageEnum.SUCCESS, list);
    }

    /**
     * 获取时延丢包
     *
     * @param
     */
    @PostMapping("/getDelayShake")
    
    
    public Result<?> getDelayShake(HttpServletRequest request,
                                   @RequestParam(required = false, defaultValue = "15") Integer durationValue, String locIp, String serverIp,
                                   Integer userId) throws InterruptedException {
        Map<String, Object> map = new HashMap<>(12);
        List<Map<String, Object>> specials = new ArrayList<>();
        TestspeedRecord record = new TestspeedRecord();
        try {
            String tokenId = request.getHeader("tokenId");// 用户标志
            // 循环获取结果集
            long time = 60 * 1000;
            while (true) {
                if (time <= 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.NDIWO"));
                }
                Object data = CacheUtil.get(tokenId + "_1");
                if (Objects.nonNull(data)) {
                    DialTestResult result = (DialTestResult) data;
                    List<DialTestData> testData = result.getResult();
                    if (testData != null && testData.size() > 0 && testData.get(0).getRoutePath() != null) {
                        String[] datas = testData.get(0).getRoutePath().split(",");
                        // 转换
                        datas = toConvertShortIP(datas);
                        specials = testSpeedService.getSpecials(datas, userId);
                        for (int i = 0; i < specials.size(); i++) {
                            specials.get(i).put("upstreamBandwidth",
                                    this.bandwidthCalculationM(specials.get(i).get("upstreamBandwidth") + ""));
                            specials.get(i).put("downstreamBandwidth",
                                    this.bandwidthCalculationM(specials.get(i).get("downstreamBandwidth") + ""));
                        }
                        record.setDelay(testData.get(0).getDelay());
                        record.setShake(testData.get(0).getShake());
                        record.setLossRate(testData.get(0).getLossRate());
                    }
                    map.put("record", record);
                    map.put("specials", specials);
                    return new Result<>(MessageEnum.SUCCESS, map);
                }
                Thread.sleep(1000);
                time -= 1000;
            }

        } catch (Exception e) {
            logger.error("获取结果列表异常：" + e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.EIGRL"));
    }

    @PostMapping("/getDelayShakeNologin")
    
    
    public Result<?> getDelayShakeNologin(HttpServletRequest request,
                                          @RequestParam(required = false, defaultValue = "15") Integer durationValue, String locIp, String serverIp,
                                          Integer userId) throws InterruptedException {
        Map<String, Object> map = new HashMap<>(12);
        List<Map<String, Object>> specials = new ArrayList<>();
        TestspeedRecord record = new TestspeedRecord();
        User user = userQueryService.findByUserId(1);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        try {
//            String tokenId2 = request.getHeader("tokenId");
            String tokenId = String.valueOf(user.getId());// 用户标志
            // 循环获取结果集
            long time = 60 * 1000;
            while (true) {
                if (time <= 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.NDIWO"));
                }
                Object data = CacheUtil.get(tokenId + "_1");
                if (Objects.nonNull(data)) {
                    DialTestResult result = (DialTestResult) data;
                    List<DialTestData> testData = result.getResult();
                    if (testData != null && testData.size() > 0 && testData.get(0).getRoutePath() != null) {
                        String[] datas = testData.get(0).getRoutePath().split(",");
                        // 转换
                        datas = toConvertShortIP(datas);
                        specials = testSpeedService.getSpecials(datas, userId);
                        for (int i = 0; i < specials.size(); i++) {
                            specials.get(i).put("upstreamBandwidth",
                                    this.bandwidthCalculationM(specials.get(i).get("upstreamBandwidth") + ""));
                            specials.get(i).put("downstreamBandwidth",
                                    this.bandwidthCalculationM(specials.get(i).get("downstreamBandwidth") + ""));
                        }
                        record.setDelay(testData.get(0).getDelay());
                        record.setShake(testData.get(0).getShake());
                        record.setLossRate(testData.get(0).getLossRate());
                    }
                    map.put("record", record);
                    map.put("specials", specials);
                    return new Result<>(MessageEnum.SUCCESS, map);
                }
                Thread.sleep(1000);
                time -= 1000;
            }

        } catch (Exception e) {
            logger.error("获取结果列表异常：" + e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.EIGRL"));
    }

    private String[] toConvertShortIP(String[] datas) {
        if (datas == null || datas.length == 0) {
            return datas;
        }
        String[] result = new String[datas.length];
        for (int i = 0; i < datas.length; i++) {
            result[i] = IpVerify.getShortIPv6(datas[i]);
        }
        return result;

    }

    private Long bandwidthCalculationM(String bandwidth) {
        if (bandwidth == null || "".equals(bandwidth)) {
            return null;
        }
//		K、M、G、T、B
        String unit = bandwidth.substring(bandwidth.length() - 1);
        String regEx = "[^0-9]";
        Pattern p = Pattern.compile(regEx);
        Matcher m = p.matcher(bandwidth);
        String ns = m.replaceAll("").trim();
        Long num = StringUtils.isEmpty(ns) ? 0L : Long.parseLong(ns);
        if (BaseConstant.BAND_WIDTH_K.equals(unit)) {
            return num / 1024;
        } else if (BaseConstant.BAND_WIDTH_M.equals(unit)) {
            return num;
        } else if (BaseConstant.BAND_WIDTH_G.equals(unit)) {
            return num * 1024;
        } else if (BaseConstant.BAND_WIDTH_T.equals(unit)) {
            return num * 1024 * 1024;
        } else {
            return num / 1024 / 1024;
        }
    }

    /**
     * 获取本地ip
     *
     * @param
     */
    @PostMapping("/getLocIp")
    
    public Result<?> getSpecial(HttpServletRequest request) throws UnknownHostException {
        Map<String, Object> map = new HashMap<>(12);
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        // 获取客户端ip
        String userIpAddr = InetAddress.getLocalHost().getHostAddress();
        String locIp = request.getRemoteAddr();
        if (BaseConstant.REMOTE_ADDRESS.equals(locIp)) {
            locIp = userIpAddr;
        }
        if (!BaseConstant.REMOTE_ADDRESS_2.equals(testSpeedIp)) {
            locIp = testSpeedIp;
        }
        map.put("locIp", locIp);
        map.put("testPort", testSpeedPort);
        return new Result(MessageEnum.SUCCESS, map);
    }

    @PostMapping("/getLocIpNologin")
    
    public Result<?> getLocIpNologin(HttpServletRequest request) throws UnknownHostException {
        Map<String, Object> map = new HashMap<>(12);
        User user = userQueryService.findByUserId(1);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        // 获取客户端ip
        String userIpAddr = InetAddress.getLocalHost().getHostAddress();
        String locIp = request.getRemoteAddr();
        if (BaseConstant.REMOTE_ADDRESS.equals(locIp)) {
            locIp = userIpAddr;
        }
        if (!BaseConstant.REMOTE_ADDRESS_2.equals(testSpeedIp)) {
            locIp = testSpeedIp;
        }
        map.put("locIp", locIp);
        map.put("testPort", testSpeedPort);
        return new Result(MessageEnum.SUCCESS, map);
    }

    @PostMapping("/send")
    
    public Result<?> send(HttpServletRequest request, String locIp, String serverIp, String serverPort, String code,
                          Integer durationValue, Integer isAutoTest) {

        try {
            if(serverIp != null && serverIp.contains("[")){
                serverIp = serverIp.replace("[","").replace("]","");
            }
            Result<?> x = checkParm(locIp, serverIp, serverPort, code, durationValue);
            if (x != null) {
                return x;
            }

            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            String tokenId = request.getHeader("tokenId");// 用户标志
            CacheUtil.remove(tokenId + "_1");
            ReachableData data = new ReachableData();
            //数据有效性校验
            Result<?> resultLocIp = testSpeedService.updateValidationLocIp(locIp, false, user);
            if (resultLocIp.getCode() != MessageEnum.SUCCESS.code()) {
                return resultLocIp;
            }
            Result<?> resultServerIp = testSpeedService.updateValidationServerIp(serverIp, false, user);
            if (resultServerIp.getCode() != MessageEnum.SUCCESS.code()) {
                return resultServerIp;
            }
            //处理是否满足在测试可用时间范围内
            Result<?> availableTimeRangeResult = handleIsAvailableTimeRange(code);
            if (availableTimeRangeResult != null) {
                if (null != isAutoTest && 1 == isAutoTest) {
                    return new Result<>(MessageEnum.FAIL_NOTTIMERANGE, "");
                } else {
                    return availableTimeRangeResult;
                }
            }
            String targetIps = locIp;
            // 拨测类型：1:TCP Trace;2:UDP Trace;3:ICMP Trace;4:TCP Ping;5:UDP Ping;6:ICMP Ping
            Integer dialType = 1;
            String probeIp = serverIp;
            data.setTokenId(tokenId);
            data.setProbeIp(probeIp);
            data.setDialType(dialType);
//			服务类型：1:在线测速服务;2:可达性服务
            data.setServeType(1);
            data.setCode(code);
            data.setDuration(durationValue);
            List<TestspeedServer> list = testSpeedService.findServer(null, null);
            List<TestspeedServer> newList = list.stream().filter(it -> it.getServerCode().equals(code)).collect(Collectors.toList());
            if (newList.size() > 0 && newList.get(0).getSendIp() != null && !newList.get(0).getSendIp().equals("")) {
                data.setProbeIp(newList.get(0).getSendIp());
            }
            if (StringUtils.isNotBlank(targetIps)) {
                String[] ips = targetIps.split(BaseConstant.COLON_SEPARATOR_2);
                if (!checkTargetIp(ips)) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("reachability.PETCTIS"));
                }
                if (ips.length == FIGURE_1) {
                    targetIps = targetIps + "-" + targetIps;
                } else if (ips.length > FIGURE_2) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("reachability.PETCTIS"));
                }

                boolean b = dialType == null;
                if (b) {
                    return new Result<>(MessageEnum.FAIL, MessageEnum.PARAM_CLASS_ERROR);
                }
                if (StringUtils.isAllBlank(probeIp)) {
                    return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR);
                }
                ReachableDialTargetInfo info = new ReachableDialTargetInfo();
                info.setIndexNumber(0);
                info.setTargetPorts(StringUtils.isNotEmpty(serverPort) ? serverPort : "2019");
                info.setTargetIps(targetIps);

                data.setData(Arrays.asList(info));
                // 转换成简写模式
                data.toConvertShortIP();
                String json = JsonUtils.obj2json(data);

                MultiValueMap<String, Object> paramMap = new LinkedMultiValueMap<>();
                paramMap.add("topic", topic);
                paramMap.add("queryParam", json);
                logger.info(
                        localeMessage.getMessage("testspeed.SR"));
                ResponseEntity<Result> entity = restTemplate.postForEntity(testserverip, paramMap, Result.class);
                if (entity != null) {
                    return entity.getBody();
                } else {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServenote.RKDIE"));
                }
            } else {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.GTLPIE"));
            }
        } catch (Exception e) {
            logger.error("reachable-executeValidate Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }

    }

    @PostMapping("/sendNologin")
    
    public Result<?> sendNologin(HttpServletRequest request, String locIp, String serverIp, String serverPort, String code,
                                 Integer durationValue, Integer isAutoTest) {

        try {
            if (StringUtils.isNotEmpty(serverIp)) {
                serverIp = serverIp.replace("[", "").replace("]", "");
            }
            Result<?> x = checkParm(locIp, serverIp, serverPort, code, durationValue);
            if (x != null) {
                return x;
            }

            User user = userQueryService.findByUserId(1);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            String tokenId = request.getHeader("tokenId");// 用户标志
            CacheUtil.remove(user.getId() + "_1");
            ReachableData data = new ReachableData();
            //数据有效性校验
            Result<?> resultLocIp = testSpeedService.updateValidationLocIp(locIp, false, user);
            if (resultLocIp.getCode() != MessageEnum.SUCCESS.code()) {
                return resultLocIp;
            }
            Result<?> resultServerIp = testSpeedService.updateValidationServerIp(serverIp, false, user);
            if (resultServerIp.getCode() != MessageEnum.SUCCESS.code()) {
                return resultServerIp;
            }
            //处理是否满足在测试可用时间范围内
            Result<?> availableTimeRangeResult = handleIsAvailableTimeRange(code);
            if (availableTimeRangeResult != null) {
                if (null != isAutoTest && 1 == isAutoTest) {
                    return new Result<>(MessageEnum.FAIL_NOTTIMERANGE, "");
                } else {
                    return availableTimeRangeResult;
                }
            }
            String targetIps = locIp;
            // 拨测类型：1:TCP Trace;2:UDP Trace;3:ICMP Trace;4:TCP Ping;5:UDP Ping;6:ICMP Ping
            Integer dialType = 1;
            String probeIp = serverIp;
            data.setTokenId(String.valueOf(user.getId()));
            data.setProbeIp(probeIp);
            data.setDialType(dialType);
//			服务类型：1:在线测速服务;2:可达性服务
            data.setServeType(1);
            data.setCode(code);
            data.setDuration(durationValue);
            List<TestspeedServer> list = testSpeedService.findServer(null, null);
            List<TestspeedServer> newList = list.stream().filter(it -> it.getServerCode().equals(code)).collect(Collectors.toList());
            if (newList.size() > 0 && newList.get(0).getSendIp() != null && !newList.get(0).getSendIp().equals("")) {
                data.setProbeIp(newList.get(0).getSendIp());
            }
            if (StringUtils.isNotBlank(targetIps)) {
                String[] ips = targetIps.split(BaseConstant.COLON_SEPARATOR_2);
                if (!checkTargetIp(ips)) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("reachability.PETCTIS"));
                }
                if (ips.length == FIGURE_1) {
                    targetIps = targetIps + "-" + targetIps;
                } else if (ips.length > FIGURE_2) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("reachability.PETCTIS"));
                }

                boolean b = dialType == null;
                if (b) {
                    return new Result<>(MessageEnum.FAIL, MessageEnum.PARAM_CLASS_ERROR);
                }
                if (StringUtils.isAllBlank(probeIp)) {
                    return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR);
                }
                ReachableDialTargetInfo info = new ReachableDialTargetInfo();
                info.setIndexNumber(0);
                info.setTargetPorts(StringUtils.isNotEmpty(serverPort) ? serverPort : "2019");
                info.setTargetIps(targetIps);

                data.setData(Arrays.asList(info));
                // 转换成简写模式
                data.toConvertShortIP();
                String json = JsonUtils.obj2json(data);

                MultiValueMap<String, Object> paramMap = new LinkedMultiValueMap<>();
                paramMap.add("topic", topic);
                paramMap.add("queryParam", json);
                logger.info(
                        localeMessage.getMessage("testspeed.SR"));
                ResponseEntity<Result> entity = restTemplate.postForEntity(testserverip, paramMap, Result.class);
                if (entity != null) {
                    return entity.getBody();
                } else {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServenote.RKDIE"));
                }
            } else {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.GTLPIE"));
            }
        } catch (Exception e) {
            logger.error("reachable-executeValidate Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }

    }

    /**
     * 处理是否在可用范围内
     *
     * @param code
     * @return
     */
    private Result<?> handleIsAvailableTimeRange(String code) {
        if (StringUtils.isNotBlank(code)) {
            TestSpeedServerConfigureVo testSpeedServerConfigureVo = testSpeedServerDao.getDetailByCode(code);
            if (null != testSpeedServerConfigureVo) {
                if (StringUtils.isNotBlank(testSpeedServerConfigureVo.getPeriod())) {
                    TestspeedServerUsableTimeVo testspeedServerUsableTimeVo = testSpeedServerDao.getTestspeedServerUsableTimeVoByTestspeedServerId(testSpeedServerConfigureVo.getId());
                    List<String> periods = Arrays.asList(testSpeedServerConfigureVo.getPeriod().split(","));
                    Integer weekDayNum = DateUtil.getcurrentDayOfWeek();
                    if (periods.contains(String.valueOf(weekDayNum))) {
                        if (null != testspeedServerUsableTimeVo) {
                            List<String> timeList = Arrays.asList(testspeedServerUsableTimeVo.getTime().split(","));
                            Boolean isAvailableTimeRange = false;
                            for (String time : timeList) {
                                String[] timeArr = time.split("-");
                                Integer startTimeHMNum = Integer.parseInt(timeArr[0]);
                                Integer endTimeHMNum = Integer.parseInt(timeArr[1]);
                                Integer currentTimeHM = DateUtil.getcurrentTimeHM();
                                if (startTimeHMNum <= currentTimeHM && currentTimeHM <= endTimeHMNum) {
                                    isAvailableTimeRange = true;
                                    break;
                                }
                            }
                            if (!isAvailableTimeRange) {
                                return new Result<>(MessageEnum.FAIL_NOTTIMERANGE, localeMessage.getMessage("testspeedServer.notTimeRange"));
                            }
                        } else {
                            return new Result<>(MessageEnum.FAIL_NOTTIMERANGE, localeMessage.getMessage("testspeedServer.notTimeRange"));
                        }
                    } else {
                        return new Result<>(MessageEnum.FAIL_NOTTIMERANGE, localeMessage.getMessage("testspeedServer.notTimeRange"));
                    }
                } else {
                    return new Result<>(MessageEnum.FAIL_NOTTIMERANGE, localeMessage.getMessage("testspeedServer.notTimeRange"));
                }
            } else {
                return new Result<>(MessageEnum.FAIL_NOTTIMERANGE, localeMessage.getMessage("testspeedServer.notExistServer"));
            }
        } else {
            return new Result<>(MessageEnum.FAIL_NOTTIMERANGE, localeMessage.getMessage("testspeedServer.notExistServer"));
        }
        return null;
    }

    private Result<?> checkParm(String locIp, String serverIp, String serverPort, String code, Integer durationValue) {
        if (StringUtils.isEmpty(locIp)) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.PleaseEnterLocal"));
        }
        ResultCk locIpResult = CheckUtil.checkIp(locIp);
        if (!locIpResult.isSuccess()) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.PETCLI"));
        }
        if (StringUtils.isEmpty(serverIp)) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.PleaseEnterServer"));
        }
        ResultCk serverIpRes = CheckUtil.checkIp(serverIp);
        if (!serverIpRes.isSuccess()) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.PETCSI"));
        }
        try {
            if (StringUtils.isEmpty(serverPort)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.PETSP"));
            }
            Integer portInt = Integer.parseInt(serverPort);
            if (portInt > BaseConstant.FIGURE_60000 || portInt < BaseConstant.FIGURE_20) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.TSPIOATE2"));
            }
        } catch (Exception e) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.PETCSP"));
        }
        if (StringUtils.isNotEmpty(code)) {
            if (code.length() > BaseConstant.FIGURE_200) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.COA0CTBE"));
            }
            if (!CheckUtil.checkName(code)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.PETCC"));
            }
        }
        if (durationValue == null) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.PEIV"));
        }
        if (durationValue != BaseConstant.FIGURE_15 && durationValue != BaseConstant.FIGURE_30 && durationValue != BaseConstant.FIGURE_60) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.PETCIV"));
        }
        return null;
    }

    private boolean checkTargetIp(String[] ips) {
        for (String ip : ips) {
            if (!IPPoolUtil.isIp(ip)) {
                return false;
            }
        }
        return true;
    }
}
