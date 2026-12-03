package com.wdkj.plugs.pathrun.dao.mysql;

import com.wdkj.plugs.model.vo.SnmpDevPortVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/***
 *
 * @author zxq(956607644 @ qq.com)
 * @date 2023/4.8.24:23
 */
@Mapper
public interface ITrendPortDataDao {

    /**
     * 根据设备id查询端口
     *
     * @param devIds
     * @return
     */
    List<SnmpDevPortVo> queryPortByDeviceId(@Param("devIds") List<Integer> devIds);

    /**
     * 根据设备id查询端口
     *
     * @param id
     * @return
     */
    SnmpDevPortVo queryPortById(@Param("id") Integer id);

}
