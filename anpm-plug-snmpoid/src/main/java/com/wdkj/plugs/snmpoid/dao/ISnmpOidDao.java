package com.wdkj.plugs.snmpoid.dao;

import java.util.List;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.DeviceModelQuery;
import com.wdkj.plugs.model.po.device.DeviceFactory;
import com.wdkj.plugs.model.po.device.DeviceModel;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.wdkj.plugs.model.bo.SnmpOidQuery;
import com.wdkj.plugs.model.po.SnmpOid;

@Mapper
public interface ISnmpOidDao {
    int deleteByPrimaryKey(Integer id);

    int insert(SnmpOid record);

    int insertSelective(SnmpOid record);

    SnmpOid selectByPrimaryKey(Integer id);

    /**
	 * : 获得snmpoid列表
	 * 
	 * @return
	 */
	PageList<SnmpOid> queryByPage(@Param("p")SnmpOidQuery snmpOidQuery, PageBounds pageBounds);

    /**
	 * 通过oid名称，设备厂家，和oid查询
	 * 
	 * @return
	 */
	Integer validateExistByNameFactoryModelNew(@Param("oidNameCn")String oidNameCn, @Param("factory")String factory, @Param("oid")String oid);

	/**
	 * 通过oid名称，设备厂家，oid，设备型号查询
	 * 
	 * @return
	 */
	Integer validateExistByNameFactoryModel(@Param("oidNameCn")String oidNameCn, @Param("factory")String factory, @Param("oid")String oid, @Param("model")String model);

	
	Integer validateExistWithoutModelWithId(@Param("oidNameCn")String oidNameCn, @Param("factory")String factory, @Param("oid")String oid, @Param("id")Integer id);

	Integer validateExistWithModelWithId(@Param("oidNameCn")String oidNameCn, @Param("factory")String factory, @Param("oid")String oid, @Param("model")String model, @Param("id")Integer id);

	void update(@Param("s")SnmpOid snmpOid);

	void delete(@Param("ids")List<Integer> ids);

	List<String> selectOidNameList();

	List<String> getDevModelList(@Param("model")String model,@Param("factory")Integer factory);

	String selectOidName(@Param("oidNameCn")String oidNameCn);

	Integer getCountBy(@Param("oidNameCn")String oidNameCn,@Param("factory") String factory,@Param("modelName") String modelName,@Param("id")Integer id);
	/**
	 * 查询列表
	 * @return
	 */
	List<DeviceFactory> querySystemDeviceFactoryList();

	/**
	 * 查询设备型号列表
	 * @param deviceModelQuery
	 * @return
	 */
	List<DeviceModel> queryDevModelList(@Param("deviceModelQuery") DeviceModelQuery deviceModelQuery);

}