package com.wdkj.plugs.devicediscover.dao;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.po.device.DeviceVoucher;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * @class: DeviceVoucherDao
 * @description:
 * @author: lh
 * @create: 2023-02-20 14:13
 **/

@Mapper
@Component
public interface DeviceVoucherDao {

    /**
     * 新增
     * @param voucher
     * @return
     */
    int add(DeviceVoucher voucher);
     /*
      * 批量插入
      */
    void batchInsert(List<DeviceVoucher> voucher);

    /**
     * 删除
     * @param ids
     * @return
     */
    int delete(Integer[] ids);

    /**
     * 根据id获取数据
     * @param id
     * @return
     */
    DeviceVoucher getById(Integer id);

    /**
     * 分页查询
     * @param name
     * @param pageBounds
     * @return
     */
    PageList<DeviceVoucher> list(@Param("name") String name, PageBounds pageBounds,@Param("orgIds") List<Integer> orgIds,@Param("voucherType")Integer voucherType);

    /**
     * 修改
     * @param voucher
     * @return
     */
    int update(@Param("voucher") DeviceVoucher voucher);

    /**
     * 根据名称和机构id查询数据
     * @param name
     * @param orgId
     * @return
     */
    List<DeviceVoucher> getByNameAndOrgId(@Param("name") String name, @Param("orgId") Integer orgId);

    /**
     * 查询凭证键值对
     * @return
     */
    List<Map<String, String>> getVoucher(@Param("orgIds") List<Integer> orgIds);

    /**
     * 查询凭证键值对
     * @return
     */
    List<Map<String, String>> getVoucherByType(@Param("orgIds") List<Integer> orgIds,@Param("voucherType")Integer voucherType);

    /**
     * 根据凭证ids查询设备
     * @param ids
     * @return
     */
    Integer queryDevById(Integer[] ids);
    /**
     * 根据凭证ids查询发现规则
     * @param ids
     * @return
     */
    Integer queryRuleById(Integer[] ids);
    /**
     * snmp凭证
     */
    void updateDevById(Integer[] ids);
    /**
     * ssh凭证
     */
    void updateDevByTsId(Integer[] ids);



}
