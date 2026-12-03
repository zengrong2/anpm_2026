package com.wdkj.plugs.rpmanger.service;


import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.SnmpRepeatQuery;
import com.wdkj.plugs.model.po.SnmpRepeat;
import com.wdkj.plugs.model.po.SnmpRepeatImportDataVerify;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.vo.VExcel;
import org.apache.ibatis.annotations.Param;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * description: 中继信息录入
 * author: liuxf
 * date: 2020-03-16 11:36
 **/
public interface IRpMangerService {

    @Deprecated
    Map<String, Object> getRepeatList(SnmpRepeatQuery repeatPojo, List<Integer> orgIds, Integer creatorId, int pageNo, int pageSize);

    Map<String, Object> getRepeatListTemp(SnmpRepeatQuery repeatPojo, List<Integer> orgIds, Integer creatorId, int pageNo, int pageSize);

    List<Map<String, Object>> data(List<Integer> orgIds);

    Integer update(SnmpRepeat snmpRepeat);

    List<List<Object>> getExcleList(MultipartFile file) throws IOException;

    List<SnmpRepeat> verify(SnmpRepeatQuery repeatPojo, List<Integer> orgIds, Integer creatorId,Integer orgId);

    List<SnmpRepeatImportDataVerify> verify(List<Integer> orgIds, Integer creatorId, Integer orgId);

    void updateDelete(String ids);

    Result excelUpdates(List<List<Object>> repeatVoList, Integer orgId);

    void excelUpdates(List<SnmpRepeat> repeatVoList);

    @Deprecated
    void excelAdds(List<List<Object>> excleList, Integer orgId);

    boolean checkTitleList(List<Object> title) throws IOException;

    List<List<Object>> makeUp(List<Object> title, List<List<Object>> excleList);

    VExcel checkdataList(List<Object> title, List<List<Object>> excleList);

    String getTemplatePath();

    Map<String, List<Object>> getExcleMap(VExcel excelPojo, List<Object> title);

    List<String> getCreateTitleList();

    List<String> getTitleList() throws IOException;

    @Deprecated
    Map<Integer,String> getCode2OperatorMap();

    @Deprecated
    Map<String, String> getCode2FactoryMap();

    Integer updateRepeatHide(String ids, Integer hideFlag);

    Integer updateAlarmConfig(SnmpRepeatQuery snmpRepeatQuery, List<Integer> orgIds, Integer creatorId);

    PageList<Map<String, Object>> getHideRepeatList(SnmpRepeatQuery snmpRepeatQuery, List<Integer> orgIds, Integer creatorId);

    SnmpRepeat getSnmpRepeatById(Integer id);

    Result removeBindWithSpecial(HttpServletRequest request, String ids);

    int selectSpecialDataAllByRepeatIds(@Param("ids") List<Integer> ids);

    Integer getRepeatStateById(Integer id);

    SnmpRepeat getRepeatById(Integer id);

    Result<?> lisenceCheck();

    String setLisenceLimit(String ids, Object data);
    /**
     * 查询重复名称
     * @param id
     * @param repeatName
     * @return
     */
    List<SnmpRepeat> selectByName(Long id,String repeatName);

    SnmpRepeat selectByById(Integer id);



    void updateMatchFlowData(SnmpRepeat snmpRepeat);

    List<Device> getSnmpDeviceList(List<Integer> orgIds, Integer id);
}
