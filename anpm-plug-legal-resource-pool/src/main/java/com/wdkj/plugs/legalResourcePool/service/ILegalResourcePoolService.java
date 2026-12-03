package com.wdkj.plugs.legalResourcePool.service;


import com.fasterxml.jackson.core.JsonProcessingException;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.LegalResourcePoolQuery;
import com.wdkj.plugs.model.bo.TecentHistorySubmit;
import com.wdkj.plugs.model.po.IllegalAccessAlarmProcessRecords;
import com.wdkj.plugs.model.po.LegalResourcePool;
import com.wdkj.plugs.model.to.FaultLinkRouteResult;
import com.wdkj.plugs.model.vo.LegalResourcePoolVo;
import com.wdkj.plugs.model.vo.VExcel;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * @author xiewenjie
 * @date 2022/5/25
 */
public interface ILegalResourcePoolService {

    PageList<LegalResourcePoolVo> getPageList(LegalResourcePoolQuery legalResourcePoolQuery);

    List<LegalResourcePoolVo> findLegalResourcePoolVoList(LegalResourcePoolQuery legalResourcePoolQuery);

    Result<?> insert(LegalResourcePool legalResourcePool);

    Result<?> checkParam(LegalResourcePool legalResourcePool);

    Result<?> delete(String ids);

    Result<?> update(LegalResourcePool legalResourcePool);

    LegalResourcePoolVo queryDataById(Integer id);

    CodeTable getIllegalAccessAlarmSwitch();

    Result<?> updateIllegalAccessAlarmSwitch(Integer id, Integer status);

    Result<?> updateResourcePool(Boolean isGenerateAlarm) throws JsonProcessingException;

    void excelExport(LegalResourcePoolQuery legalResourcePoolQuery, HttpServletResponse response,HttpServletRequest request);

    Result readExcel(MultipartFile files,HttpServletRequest request);

    void excelFile(HttpServletResponse response, List<String> title, List<List<Object>> list)throws IOException;

    void repeatExcelExport(HttpServletRequest request, HttpServletResponse response, String jsonStr) throws IOException;

    Result<VExcel> excelInsert(List<List<Object>> excleList);

    List<FaultLinkRouteResult> getTopologyByAlarmId(Integer alarmId);

    void inertTecentHistory(User user, TecentHistorySubmit submit);

    PageList<IllegalAccessAlarmProcessRecords> getIllegalAccessAlarmProcessRecordsListByAlarmId(Integer reportId, Integer pageNo, Integer pageSize);


    void scheduleUpdateResourcePool() throws JsonProcessingException;
}
