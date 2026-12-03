package com.wdkj.plugs.testspeed.web;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.constant.DiagnosisConstant;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.po.PcServer;
import com.wdkj.plugs.model.po.PcTestSpeedTask;
import com.wdkj.plugs.model.po.TestspeedRules;
import com.wdkj.plugs.model.po.TestspeedServer;
import com.wdkj.plugs.testspeed.service.IPcTestSpeedService;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.ip.IPCheckUtil;
import com.wdkj.plugs.utils.string.StringUtils;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

@RestController
@RequestMapping("/pcTestSpeed")

public class PcTestSpeedController extends MController {
	@Autowired
	private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(PcTestSpeedController.class);

    private static final Pattern P1 = Pattern.compile("[1-7]*");

    @Autowired
    private IPcTestSpeedService pcTestSpeedService;
    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;

    @PostMapping("/list")
//    
    
    
    public Result<?> getList(HttpServletRequest request, @RequestParam(required = false, defaultValue = "1") Integer pageNo,
                             @RequestParam(required = false, defaultValue = "10") Integer pageSize,@RequestParam(required = false)Integer orgId,
                             @RequestParam(required = false)String keyword){

        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            if (pageNo == null || pageSize == null){
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("monitorServer.PNOPQCBE"));
            }
            PageList<PcServer> record = pcTestSpeedService.getList(orgId, keyword, pageNo, pageSize, user);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(record, new ArrayList<>(record), pageSize));
        } catch (Exception e) {
            logger.error("pcTestSpeed-list Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);

    }

    @PostMapping("/addPcServer")
//    
    
    
    public Result<?> addPcServer(PcServer pcServer, HttpServletRequest request){
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        String checkResult = paramVail(pcServer);
        if (StringUtils.isNotEmpty(checkResult)){
            return new Result<>(MessageEnum.FAIL, checkResult);
        }
        try {
            //先进行数据重复校验
            Boolean repeat = pcTestSpeedService.checkRepeat(pcServer);
            if (repeat){
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.APWTSNAEUTO"));
            }
            pcServer.setCreatorId(user.getId());
            pcTestSpeedService.addPcServer(pcServer);
        } catch (Exception e){
            logger.error("pcTestSpeed-addPcServer Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL,MessageEnum.SYS_ERROR);
        }
        LogContent data = new LogContent();
        data.setId(pcServer.getId() !=null ? String.valueOf(pcServer.getId()) : "");
        data.setName(pcServer.getName());
        return new Result<>(MessageEnum.SUCCESS,data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @PostMapping("/updatePcServer")
//    
    
    
    public Result<?> updatePcServer(PcServer pcServer, HttpServletRequest request){
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        String checkResult = paramVail(pcServer);
        if (StringUtils.isNotEmpty(checkResult)){
            return new Result<>(MessageEnum.FAIL, checkResult);
        }
        try {
            //先进行数据重复校验
            Boolean repeat = pcTestSpeedService.checkRepeat(pcServer);
            if (repeat){
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.APWTSNAEUTO"));
            }
            String result = pcTestSpeedService.updatePcServer(pcServer);
            if (StringUtils.isNotEmpty(result)){
                return new Result<>(MessageEnum.FAIL, result);
            }
        } catch (Exception e){
            logger.error("pcTestSpeed-updatePcServer Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL,MessageEnum.SYS_ERROR);
        }
        LogContent data = new LogContent();
        data.setId(pcServer.getId() !=null ? String.valueOf(pcServer.getId()) : "");
        data.setName(pcServer.getName());
        return new Result<>(MessageEnum.SUCCESS,data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @PostMapping("/getTestSpeedRules")
    
    
    public Result<?> getTestSpeedRules(HttpServletRequest request, String pcCode){
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if (StringUtils.isEmpty(pcCode)){
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.pcCodeCannot"));
        }
        try {
            TestspeedRules rules = pcTestSpeedService.getTestSpeedRules(pcCode);
            return new Result<>(MessageEnum.SUCCESS, rules);
        } catch (Exception e){
            logger.error("pcTestSpeed-getTestSpeedRules Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL,MessageEnum.SYS_ERROR);
        }
    }



    @PostMapping("/deletePcServer")
//    
    
    
    public Result<?> deletePcServer(String ids, HttpServletRequest request){
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if (StringUtils.isEmpty(ids)){
            return new Result<>(MessageEnum.FAIL,MessageEnum.OPT_ID_EMPTY.lable());
        }
        LogContent data = new LogContent();

        try {
            Integer notExsit = pcTestSpeedService.idCheck(ids);
            if (notExsit.equals(ids.split(COMMA).length)){
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.IDNEDF"));
            }
            data.setId(ids);
            data.setName(sysAuditLogQueryService.queryNameByIdsArr("pc_server","name","id",ids));
            pcTestSpeedService.delPcServer(ids);
        } catch (Exception e){
            logger.error("pcTestSpeed-deletePcServer Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL,MessageEnum.SYS_ERROR);
        }

        return new Result<>(MessageEnum.SUCCESS,data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @PostMapping("/immediately")
    
    
    public Result<?> immediately(HttpServletRequest request, String pcCodes, Integer serverId){
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if (StringUtils.isEmpty(pcCodes)){
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.PELCBE"));
        }
        if (serverId == null){
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.SICBE"));
        }
        try {
            return  pcTestSpeedService.makeTask(serverId, pcCodes);
        } catch (Exception e){
            logger.error("pcTestSpeed-immediately Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL,MessageEnum.SYS_ERROR);
        }
    }

    @PostMapping("/testSpeedPlan")
    
    
    public Result<?> testSpeedPlan(PcServer pc, HttpServletRequest request){
        User user = Context.getCurrentUser(request);
//        if (user == null) {
//            return new Result<>(MessageEnum.LOGIN_NO);
//        }
        if (StringUtils.isEmpty(pc.getIds())){
            return new Result<>(MessageEnum.FAIL, MessageEnum.OPT_ID_EMPTY.lable());
        }
        try {
            String result = null;
            if (pc.getIsStart().equals(1)) {
                String check = testRuleCheck(pc);
                if (StringUtils.isNotEmpty(check)){
                    return new Result<>(MessageEnum.FAIL, check);
                }
                result = pcTestSpeedService.testSpeedPlan(pc);
            } else {
                // 检查PC端之前是否存在或计划处于开启状态
                // 如果存在则修改状态关闭
                String ids = pc.getIds();
                String[] idList = ids.split(",");
                Arrays.stream(idList).forEach(id ->{
                    PcServer server = pcTestSpeedService.getPcServerById(id);
                    if (server != null) {
                        TestspeedRules rule = pcTestSpeedService.getTestSpeedRules(server.getCode());
                        if (rule != null && STRING_1.equals(rule.getIsStart())) {
                            pcTestSpeedService.updateRuleStatus(server.getCode());
                        }
                    }
                });
                return new Result<>(MessageEnum.SUCCESS, localeMessage.getMessage("testspeed.TSTPINEAINATTSTP"));
            }
            if (StringUtils.isNotEmpty(result)){
                return new Result<>(MessageEnum.FAIL, result);
            }
        } catch (Exception e){
            logger.error("pcTestSpeed-testSpeedPlan Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, MessageEnum.SYS_ERROR);
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    private String paramVail(PcServer pcServer){
        if (StringUtils.isEmpty(pcServer.getName())){
            return localeMessage.getMessage("testspeed.PCNameCannot");
        }
        if (pcServer.getName().length() > FIGURE_30){
            return localeMessage.getMessage("testspeed.TPNCETC");
        }
        if (StringUtils.isEmpty(pcServer.getIp())){
            return localeMessage.getMessage("testspeed.PCIPCannotBe");
        }
        if(!IPCheckUtil.isCorrectIp(pcServer.getIp())){
            return localeMessage.getMessage("testspeed.PCIPFormatError");
        }
        if (pcServer.getId() == null && pcServer.getOrgId() == null){
            return localeMessage.getMessage("testspeed.OCBE");
        }
        if (!pcTestSpeedService.checkOrg(pcServer.getOrgId())){
            return localeMessage.getMessage("deviceDiscover.ODNE");
        }
        if (StringUtils.isNotEmpty(pcServer.getRemarks()) && pcServer.getRemarks().length() > FIGURE_200){
            return localeMessage.getMessage("testspeed.TLOTRCCE2C");
        }

        if (StringUtils.isNotEmpty(pcServer.getId()) && pcServer.getIsStart().equals(1)){
            String check = testRuleCheck(pcServer);
            if (check != null){
                return check;
            }
        }
        return null;
    }

    private String testRuleCheck(PcServer pcServer){
        String start = pcServer.getStartDate();
        String end = pcServer.getEndDate();
        if (StringUtils.isEmpty(start)){
            return localeMessage.getMessage("testspeed.SPSTCBE");
        }
        if (StringUtils.isEmpty(end)){
            return localeMessage.getMessage("testspeed.SPETCBE");
        }
        ResultCk resultCk = CheckUtil.checkDate(start);
        if (!resultCk.isSuccess()){
            return localeMessage.getMessage("testspeed.SPB") + resultCk.getMsg();
        }
        resultCk = CheckUtil.checkDate(end);
        if (!resultCk.isSuccess()){
            return localeMessage.getMessage("testspeed.SpeedtestPlan") + resultCk.getMsg();
        }
        if (start.compareTo(end) > 0){
            return localeMessage.getMessage("monitorServer.STMBLTET");
        }
        if (pcServer.getServerId() == null){
            return localeMessage.getMessage("testspeed.TSICBE");
        }
        // 检查serverId是否存在
        TestspeedServer testspeedServer = pcTestSpeedService.getSpeedServerById(pcServer.getServerId());
        if (testspeedServer == null){
            return localeMessage.getMessage("testspeed.serverIdDoes");
        }
        String period = pcServer.getPeriod();
        if (StringUtils.isEmpty(period)){
            return localeMessage.getMessage("testspeed.SPPCBE");
        }
        String[] periods = period.split(",");
        if (periods.length > FIGURE_7){
            return localeMessage.getMessage("testspeed.TSTPPCE7");
        }
        for (String per : periods) {
            if (!isWeekNumeric(per)){
                return localeMessage.getMessage("testspeed.TSTPCPIOTNRPEAIF1T7");
            }
        }
        if (StringUtils.isEmpty(pcServer.getTestspeedTimes())){
            return localeMessage.getMessage("testspeed.SPTPCBE");
        } else if (pcServer.getTestspeedTimes().split(COMMA).length > FIGURE_10){
            return localeMessage.getMessage("testspeed.TSTPTPCE1");
        }
        int isStart0 = 0;
        int isStart1 = 1;
        if (pcServer.getIsStart() == null){
            return localeMessage.getMessage("testspeed.WTSTPIECBE");
        } else if (!pcServer.getIsStart().equals(isStart0) && !pcServer.getIsStart().equals(isStart1)){
            return localeMessage.getMessage("testspeed.WTSTPIEONPE");
        }
        return null;
    }

    /**
     * 判断输入字符是否是正确的星期代表数字
     */
    private boolean isWeekNumeric(String str){
        return P1.matcher(str).matches();

    }

}
