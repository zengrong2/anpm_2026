package com.wdkj.plugs.devicediscover.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.DeviceModelQuery;
import com.wdkj.plugs.model.po.device.DeviceModel;
import com.wdkj.plugs.model.vo.DeviceModelVo;
import com.wdkj.plugs.model.vo.VExcel;
import org.apache.ibatis.annotations.Param;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * @class: IDeviceModelService
 * @description:
 * @author: penglei
 * @create: 2023-03-07
 **/

public interface IDeviceModelService {


    /**
     * 新增
     * @param deviceModel
     * @return
     * @throws Exception
     */
    Result<?> add(DeviceModel deviceModel);

    /**
     * 删除
     * @param ids
     * @return
     */
    Result<?> delete(String ids);

    /**
     * 根据id获取数据
     * @param id
     * @return
     */
    DeviceModelVo getById(Integer id);

    /**
     * 分页查询
     * @param deviceModelQuery
     * @return
     */
    PageList<DeviceModelVo> list(DeviceModelQuery deviceModelQuery);

    /**
     * 修改
     * @param deviceModel
     * @return
     */
    Result<?> update(DeviceModel deviceModel);

    /**
     * 根据设备厂商或者设备类型查询设备型号
     * @param deviceType
     * @param deviceFactory
     * @return
     */
    Integer getByParam(Integer deviceType, Integer deviceFactory);

    /**
     * 查询设备型号列表
     * @param deviceModelQuery
     * @return
     */
    List<DeviceModel> queryList(DeviceModelQuery deviceModelQuery);

    /**
     * 设备型号导入
     * @param file
     * @param request
     * @return
     * @throws Exception
     */
    VExcel readExcel(MultipartFile file, HttpServletRequest request) throws Exception;
}
