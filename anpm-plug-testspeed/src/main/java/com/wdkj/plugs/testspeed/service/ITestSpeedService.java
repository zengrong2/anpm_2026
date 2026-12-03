package com.wdkj.plugs.testspeed.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.po.*;

import java.util.List;
import java.util.Map;

public interface ITestSpeedService {

    PageList<TestspeedRecord> getPage(List<Integer> orgIds, Integer creatorId, String startTime, String endTime, Integer speedType, Integer terminalType, Integer orgId, String datas, Integer pageNo, Integer pageSize);

    Integer getByIds(String[] idss);

    void delete(String[] idss);

    List<TestspeedServer> findServer(List<Integer> orgIds, Integer creatorId);

    Map<String,Object> findRulesByUserId(Integer creatorId);

    List<Map<String,Object>> getSpecials(String[] datas, Integer userId);

    List<Map<String, Object>> findDictByType(String type);

    void addRecord(TestspeedRecord record);

    void addRules(TestspeedRules rules);

    int getByServerId(Integer serverId);

    Result<?> updateValidationLocIp(String locIp, boolean b, User user);

    Result<?> updateValidationServerIp(String serverIp, boolean b, User user);
}
