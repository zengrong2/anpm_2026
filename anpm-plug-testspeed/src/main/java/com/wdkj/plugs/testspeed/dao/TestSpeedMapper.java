package com.wdkj.plugs.testspeed.dao;

import com.wdkj.plugs.model.po.TestspeedRecord;
import com.wdkj.plugs.model.po.TestspeedRules;
import com.wdkj.plugs.model.po.TestspeedServer;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 在线测速
 *
 * @author zmh
 * @date 2021/08/3
 */
@Mapper
public interface TestSpeedMapper {

    List<TestspeedRecord> getPage(@Param("orgIds") List<Integer> orgIds,@Param("creatorId")  Integer creatorId,
                                      @Param("startTime")String startTime, @Param("endTime")String endTime,
                                      @Param("speedType")Integer speedType,@Param("terminalType")Integer terminalType,
                                      @Param("orgId")Integer orgId,@Param("datas")String datas);

    Integer getByIds(@Param("idss")String[] idss);

    void delete(@Param("idss")String[] idss);

    List<TestspeedServer> findServer(@Param("orgIds") List<Integer> orgIds,@Param("creatorId")  Integer creatorId);

    Map<String,Object>  findRulesByUserId(@Param("creatorId") Integer creatorId);

    List<Map<String,Object>> getSpecials(@Param("datas")String[] datas,@Param("orgIds") List<Integer> orgIds,@Param("creatorId")  Integer creatorId);

    List<Map<String, Object>> findDictByType(@Param("type")String type);

    void addRecord(@Param("record")TestspeedRecord record);

    void addRules(@Param("rules")TestspeedRules rules);

    void updateRules(@Param("rules")TestspeedRules rules);

    void updRecord(@Param("record")TestspeedRecord record);

    List<Map<String,Object>>  getUserRoleRange(@Param("userId")Integer userId);

    List<Integer> getOrgsByOrgId(@Param("orgId")String orgId);

    TestspeedRecord getByCode(@Param("code")String code);

    int getByServerId(Integer serverId);
}