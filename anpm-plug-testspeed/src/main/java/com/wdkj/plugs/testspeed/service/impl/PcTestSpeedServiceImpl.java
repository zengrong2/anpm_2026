package com.wdkj.plugs.testspeed.service.impl;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.model.po.PcServer;
import com.wdkj.plugs.model.po.PcTestSpeedTask;
import com.wdkj.plugs.model.po.TestspeedRules;
import com.wdkj.plugs.model.po.TestspeedServer;
import com.wdkj.plugs.testspeed.dao.PcTestSpeedMapper;
import com.wdkj.plugs.testspeed.service.IPcTestSpeedService;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

@Service
@Transactional(rollbackFor = Exception.class)
public class PcTestSpeedServiceImpl implements IPcTestSpeedService {
	@Autowired
	private LocaleMessage localeMessage;

    private static final String PREFIX = "PC";

    @Autowired
    private PcTestSpeedMapper mapper;
    @Autowired
    private IOrgQueryService orgQueryService;

    @Override
    public PageList<PcServer> getList(Integer ordId, String keyword, Integer pageNo, Integer pageSize, User user) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        // 获取指定机构下的所有子级机构号
        List<Integer> orgIds = null;
        if (ordId != null){
            orgIds = new ArrayList<>();
            List<Org> orgs = orgQueryService.queryChildrenOrgById(ordId);
            if (orgs != null && orgs.size() > 0){
                for (Org org : orgs) {
                    orgIds.add(org.getId());
                }
            }
            orgIds.add(ordId);
        }
        List<Integer> orgs = new ArrayList<>();
        Integer userId = null;
        int roleRange=user.getRoleRange().intValue();
        if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange){
            orgs = user.getOrg().getChildrenIds();
        } else if (Role.AUTH_PERM_SELF == roleRange){
            userId = user.getId();
        }
        PageList<PcServer> record = mapper.getList(keyword, orgIds, orgs, userId, pageBounds);
        return record;
    }

    @Override
    public void addPcServer(PcServer pc) {
        String pcCode = PREFIX + DateUtil.date2Str(new Date(), "yyyyMMddHHmmssSSS");
        pc.setCode(pcCode);
        pc.setCreateTime(new Date());
        mapper.addPcServer(pc);
    }

    @Override
    public String updatePcServer(PcServer pc) {
        // 修改前，先确认未被删除
        PcServer pcServer = mapper.getPcById(pc.getId());
        if (pcServer == null){
            return localeMessage.getMessage("testspeed.UFUOHBD");
        }
        if (!pcServer.getOrgId().equals(pc.getOrgId())){
            return localeMessage.getMessage("testspeed.ONCBC");
        }
        // 当测速计划开启时更新或者新增测速计划
        if (pc.getIsStart().equals(1)) {
            // 确认测速计划时间段间隔时间大于5分钟
            try {
                Boolean timeInterval = checkTimeInterval(pc.getTestspeedTimes());
                if (!timeInterval) {
                    return localeMessage.getMessage("testspeed.TATPOTTPETPMBGTOET5M");
                }
            } catch (Exception e) {
                return localeMessage.getMessage("testspeed.SPTPDFE");
            }
            // 在修改时，会新增或者修改测速计划
            pc.setCode(pcServer.getCode());
            rulesHandle(pc);
        } else {
            // 检查PC端之前是否存在或计划处于开启状态
            // 如果存在则修改状态关闭
            TestspeedRules rule = getTestSpeedRules(pcServer.getCode());
            if (rule != null && STRING_1.equals(rule.getIsStart())){
                mapper.updateRuleStatus(pcServer.getCode());
            }
        }
        mapper.updatePcServer(pc);
        return null;
    }

    @Override
    public List<String> checkPcIsRunByCode(List<String> codes) {
        List<String> list = mapper.checkPcIsRunByCode(codes);
        return list;
    }

    @Override
    public void delPcServer(String ids) {
        String[] idList = ids.split(",");
        // 删除测试记录
        mapper.delTestSpeedRecord(idList);
        // 删除任务
        mapper.delTestSpeedTask(idList);
        // 删除测速计划

        // 删除PC测速信息
        mapper.delPcServer(idList);
    }

    @Override
    public Boolean checkRepeat(PcServer pc) {
        Integer repeat = mapper.checkRepeat(pc);
        return checkMethod(repeat);
    }

    @Override
    public  List<String> checkPcStatus(List<String> codes) {
        List<String> codeList = mapper.checkPcStatus(codes);
        return codeList;
    }

    @Override
    public Result<?> makeTask(Integer serverId, String pcCodes) {
        // 验证服务器是否存在
        TestspeedServer testspeedServer = getSpeedServerById(serverId);
        if (testspeedServer == null){
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.ServerIDDoes"));
        }
        // 验证pccodes是否都存在
        String[] codes = pcCodes.split(",");
        List<String> codeList = new ArrayList<>();
        int notExsit = 0;
        for (String code : codes) {
            if (!checkMethod(mapper.checkPcCode(code))){
                notExsit++;
            } else {
                codeList.add(code);
            }
        }
        if (codes.length == notExsit){
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.AllPcCodesDo"));
        }
        List<String> onlineCode = checkPcStatus(codeList);
        if (onlineCode.size() == 0) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.TPSIOACMS"));
        }
        List<String> runList = checkPcIsRunByCode(onlineCode);
        List<String> execList = new ArrayList<>();
        if (runList.size() == onlineCode.size()){
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.TPSTIIPPTAL"));
        } else {
            if (runList.size() == 0){
                execList = onlineCode;
            } else {
                for (String online : onlineCode) {
                    if (!runList.contains(online)){
                        execList.add(online);
                    }
                }
            }
        }
        // 写入任务表
        execList.forEach(code ->{
            PcTestSpeedTask task = new PcTestSpeedTask();
            task.setPcCode(code);
            task.setServerCode(testspeedServer.getServerCode());
            task.setServerIp(testspeedServer.getServerIp());
            task.setServerPort(testspeedServer.getServerPort());
            task.setCreateTime(new Date());
            mapper.makeTask(task);
        });
        return new Result<>(MessageEnum.SUCCESS);
    }

    @Override
    public String testSpeedPlan(PcServer pc) {
        // 确认测速计划时间段间隔时间大于5分钟
        try {
            Boolean timeInterval = checkTimeInterval(pc.getTestspeedTimes());
            if (!timeInterval){
                return localeMessage.getMessage("testspeed.TATPOTTPETPMBGTOET5M");
            }
        } catch (Exception e){
            return localeMessage.getMessage("testspeed.SPTPDFE");
        }
        String ids = pc.getIds();
        String[] idList = ids.split(",");
        List<PcServer> pcList = mapper.getPcListById(idList);
        pcList.forEach(pcServer -> {
            pc.setCreatorId(pcServer.getCreatorId());
            pc.setCode(pcServer.getCode());
            pc.setOrgId(pcServer.getOrgId());
            rulesHandle(pc);
        });
        return null;
    }

    @Override
    public TestspeedRules getTestSpeedRules(String pcCode) {
        return mapper.getRules(pcCode);
    }

    @Override
    public PcServer getPcServerById(String id) {
        return mapper.getPcById(id);
    }

    /**
     * 检查批量删除pc中的id是否存在
     */
    @Override
    public Integer idCheck(String ids) {
        int notExsit = 0;
        String[] idList = ids.split(",");
        for (String id : idList) {
            PcServer pc = mapper.getPcById(id);
            if (pc == null){
                notExsit++;
            }
        }
        return notExsit;
    }

    @Override
    public TestspeedServer getSpeedServerById(Integer serverId) {
        return mapper.getSpeedServerById(serverId);
    }

    @Override
    public Boolean checkPcServer(String pcCode) {
        return checkMethod(mapper.checkPcCode(pcCode));
    }

    @Override
    public Boolean checkOrg(Integer orgId) {
        return mapper.checkOrg(orgId) > 0;
    }

    @Override
    public Integer updateRuleStatus(String pcCode) {
        return mapper.updateRuleStatus(pcCode);
    }

    private Boolean checkMethod(Integer resultCount){
        if (resultCount > 0){
            return true;
        }
        return false;
    }

    private void rulesHandle(PcServer pc){
        TestspeedRules rules = null;
        rules = mapper.getRules(pc.getCode());
        if (rules == null){
            rules = new TestspeedRules();
            rules.setCreatorId(pc.getCreatorId());
            rules.setCreateTime(new Date());
            rules.setPcCode(pc.getCode());
            rules.setTerminalType(2);
        }
        rules.setDelFlag(pc.getDuration());
        rules.setServerId(pc.getServerId());
        rules.setStartDate(pc.getStartDate());
        rules.setEndDate(pc.getEndDate());
        rules.setOrgId(pc.getOrgId());
        rules.setPeriod(pc.getPeriod());
        rules.setTestspeedTimes(pc.getTestspeedTimes());
        rules.setIsStart(String.valueOf(pc.getIsStart()));
        if (rules.getId() != null){
            mapper.updateRules(rules);
        } else{
            mapper.addRules(rules);
        }
    }

    private Boolean checkTimeInterval(String times){
        boolean result = true;
        String[] timeList = times.split(",");
        if (timeList.length < FIGURE_2){
            return result;
        }
        for (int i = 0; i < timeList.length-1; i++) {
            Integer mins = countMins(timeList[i], timeList[i + 1]);
            // 间隔时间必须大于等于5分钟
            if (mins < 5){
                result = false;
            }
        }
        return result;
    }

    private Integer countMins(String time1, String time2){
        String[] timeList1 = time1.split(":");
        String[] timeList2 = time2.split(":");
        int timeMins1 = 0;
        int timeMins2 = 0;
        if(STRING_23.equals(timeList1[0]) && STRING_00.equals(timeList2[0])){
            timeMins1 = Integer.parseInt(timeList1[1]) - 60;
            timeMins2 = Integer.parseInt(timeList2[1]);
        } else {
            timeMins1 = Integer.parseInt(timeList1[0]) * 60 + Integer.parseInt(timeList1[1]);
            timeMins2 = Integer.parseInt(timeList2[0]) * 60 + Integer.parseInt(timeList2[1]);
        }
        if (timeMins1 > timeMins2){
            return  timeMins1 - timeMins2;
        } else {
            return timeMins2 - timeMins1;
        }
    }
}
