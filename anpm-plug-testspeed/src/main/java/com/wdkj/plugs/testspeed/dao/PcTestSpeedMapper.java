package com.wdkj.plugs.testspeed.dao;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.po.PcServer;
import com.wdkj.plugs.model.po.PcTestSpeedTask;
import com.wdkj.plugs.model.po.TestspeedRules;
import com.wdkj.plugs.model.po.TestspeedServer;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PcTestSpeedMapper {

    PageList<PcServer> getList(@Param("keyword")String keyword, @Param("orgIds") List<Integer> orgIds, @Param("orgs") List<Integer> orgs, @Param("userId") Integer userId, PageBounds pageBounds);

    Integer addPcServer(PcServer pc);

    Integer updatePcServer(PcServer pc);

    Integer checkIsRun(@Param("id")String id);

    List<String> checkPcIsRunByCode(@Param("codeList")List<String> codeList);

    Integer delPcServer(@Param("ids") String[] ids);

    Integer delTestSpeedRecord(@Param("ids") String[] ids);

    Integer delTestSpeedTask(@Param("ids") String[] ids);

    Integer checkRepeat(PcServer pc);

    List<String> checkPcStatus(@Param("codeList")List<String> codeList);

    Integer makeTask(PcTestSpeedTask task);

    TestspeedRules getRules(@Param("pcCode")String pcCode);

    Integer updateRules(TestspeedRules rules);

    Integer addRules(TestspeedRules rules);

    List<PcServer> getPcListById(@Param("ids") String[] ids);

    Integer delTestSpeedPlan(@Param("ids") String[] ids);

    PcServer getPcById(@Param("id")String id);

    TestspeedServer getSpeedServerById(@Param("serverId")Integer serverId);

    Integer checkPcCode(@Param("pcCode")String pcCode);

    Integer checkOrg(@Param("orgId") Integer orgId);

    Integer updateRuleStatus(@Param("pcCode")String pcCode);

}
