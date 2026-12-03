package com.wdkj.plugs.testspeed.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.po.PcServer;
import com.wdkj.plugs.model.po.PcTestSpeedTask;
import com.wdkj.plugs.model.po.TestspeedRules;
import com.wdkj.plugs.model.po.TestspeedServer;

import java.util.List;

public interface IPcTestSpeedService {

    PageList<PcServer> getList(Integer ordId,String keyWord, Integer pageNo, Integer pageSize, User user);

    void addPcServer(PcServer pc);


    String updatePcServer(PcServer pc);

    List<String> checkPcIsRunByCode(List<String> codes);

    void delPcServer(String ids);

    Boolean checkRepeat(PcServer pc);

    List<String> checkPcStatus(List<String> codes);

    Result<?> makeTask(Integer serverId, String pcCodes);

    String testSpeedPlan(PcServer pc);

    TestspeedRules getTestSpeedRules(String pcCode);

    PcServer getPcServerById(String id);

    Integer idCheck(String ids);

    TestspeedServer getSpeedServerById(Integer serverId);

    Boolean checkPcServer(String pcCode);

    Boolean checkOrg(Integer orgId);

    Integer updateRuleStatus(String pcCode);

}
