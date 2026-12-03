package com.wdkj.plugs.devicediscover.dao;

import com.wdkj.plugs.model.po.device.DevPort;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 设备端口信息
 * @author : penglie
 */
@Mapper
public interface DevPortDao {

    /**
     * 查询设备端口信息列表
     * @param devPort
     * @return
     */
    List<DevPort> queryList(@Param("devPort") DevPort devPort);

    /**
     * 根据id查询设备端口信息
     * @param id
     * @return
     */
    DevPort getById(@Param("id") Integer id);

    /**
     * 新增
     * @param list
     * @return
     */
    void batchInsert(List<DevPort> list,@Param("devId") Integer devId);
    /**
     * 修改
     * @param devPort
     * @return
     */
    void update(DevPort devPort);


    void updateRemarks(DevPort devPort);


    /**
     * 删除
     * @param id
     * @return
     */
    int delete(@Param("id") Integer id,@Param("devId") Integer devId);
    /**
     * 批量删除除了集合中的设备端口数据
     * @param ids
     * @param devId
     * @return
     */
    int batchDelete(@Param("ids") List<Integer> ids,@Param("devId") Integer devId);

    /**
     * 批量删除设备端口关系表数据
     * @param ids
     * @return
     */
    int batchDeleteRel(@Param("ids") List<Integer> ids);

    /**
     * 查询端口名称、端口ip、端口mac是否在表中存在
     * @return
     */
    int queryIsExist(@Param("entity") DevPort entity);

    /**
     * 批量删除设备端口数据
     * @param ids 端口ids
     * @return
     */
    void batchDeleteDevPort(List<Integer> ids);

    void batchDeleteSpecialMatchFlowByDevId(@Param("ids")List<Integer> ids, @Param("devId")Integer devId);
    /**
     * 查询排除当前ids的端口
     * @param ids 端口ids
     * @return
     */
    List<Integer> queryByNotIds(Integer devId,List<Integer> ids);

    void batchDeleteAlarmDerive(@Param("ids") List<Integer> ids);

    void batchDeleteAlarmDeriveHistory(@Param("ids") List<Integer> ids);

    void batchDeleteAlarm(@Param("ids") List<Integer> ids);

    void batchDeleteAlarmHistory(@Param("ids") List<Integer> ids);

    List<DevPort> queryPortList(@Param("devIds")  List<Integer> devIds);
}