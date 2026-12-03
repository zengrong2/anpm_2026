package com.wdkj.plugs.devicediscover.service;

import com.wdkj.plugs.model.po.device.DevPort;
import org.apache.ibatis.annotations.Param;

import java.util.List;


/**
 * @author penglei
 * @date 2023/03/23
 */
public interface IDevPortService {


    /**
     * 查询设备接口信息列表
     * @return
     */
    List<DevPort> queryList(DevPort devPort);

    List<DevPort> queryPortList(List<Integer> devIds);

    /**
     * 新增
     * @param list
     * @return
     */
    void batchInsert(List<DevPort> list,Integer devId);
    /**
     * 修改
     * @param devPort
     * @return
     */
    void update(DevPort devPort);

    /**
     * 删除
     * @param id
     * @return
     */
    void delete(Integer id, Integer devId);
    /**
     * 批量删除除了集合中的设备端口数据
     * @param ids
     * @param devId
     * @return
     */
    void batchDelete(List<Integer> ids, Integer devId);


    /**
     * 批量删除设备端口数据
     */
    void batchDeleteDevPort(String ids);

    /**
     * 查询端口名称、端口ip、端口mac是否在表中存在
     * @param ifName
     * @param ifMac
     * @param ifIp
     * @return
     */
    Integer queryIsExist(DevPort entity);
    /**
     * 查询排除当前ids的端口
     * @param ids 端口ids
     * @return
     */
    List<Integer> queryByNotIds(Integer devId,List<Integer> ids);


}
