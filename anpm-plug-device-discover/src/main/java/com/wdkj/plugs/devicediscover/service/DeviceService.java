package com.wdkj.plugs.devicediscover.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.model.po.device.*;
import com.wdkj.plugs.model.vo.VExcel;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;

/**
 * @class: DeviceService
 * @description:
 * @author: lh
 * @create: 2023-02-28 17:07
 **/

public interface DeviceService {


    /**
     * 分页查询
     * @param query
     * @param orgIds
     * @return
     */
    PageList<Device> list(DeviceQuery query, List<Integer> orgIds);
    List<Device> queryDevList(DeviceQuery query, List<Integer> orgIds);
    List<Device> data(List<Integer> orgIds);

    /**
     * 新增
     * @param device
     * @return
     */
    int add(Device device);


    void addDeviceGroup(String ids,Integer groupId);

    /**
     * 修改
     * @param device
     * @return
     */
    int update(Device device);

    /**
     * 删除
     * @param ids
     * @return
     */
    int delete(Integer[] ids);

    /**
     * 根据id查询
     * @param id
     * @return
     */
    Device getById(Integer id);

    void excelExport(DeviceQuery query, List<Integer> orgIds) throws IOException;

    void download(HttpServletResponse response) throws IOException;


    VExcel readExcel(MultipartFile file, HttpServletRequest request) throws Exception;

    List<List<Object>> getExcleList(MultipartFile file);

    List<String> getTitleList()throws IOException ;

    String getTemplatePath() ;

    void repeatExcelExport(HttpServletResponse response,String jsonStr) throws IOException;

    void adds(List<List<Object>> excleList, HttpServletRequest request,User user) throws ServiceException;

    String getCode(Device device);

    List<InterfaceDataTable> findListByKey(InterfaceDataTable interfaceDataTable);

    void init();
    void clear();

    void deletePostChangeAlarmData(Integer[] ids);
    void deleteAlarmDataOther(Integer[] ids);

    PageList<DeviceRestartLog> queryRestartLog(DeviceRestartLogQuery query);

    List<DevPort> findPortByDeviceId(Integer deviceId);

    Result<?> devGroupParamValidate(String ids, Integer groupId);

    void sendKafkaMessage(Integer[] ids);
}
