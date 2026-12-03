package com.wdkj.plugs.testspeed.dao;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.TestSpeedServerConfigureQuery;
import com.wdkj.plugs.model.po.DialTaskTime;
import com.wdkj.plugs.model.po.SysLogo;
import com.wdkj.plugs.model.po.TestSpeedServerConfigure;
import com.wdkj.plugs.model.po.TestspeedServerUsableTime;
import com.wdkj.plugs.model.vo.TestSpeedServerConfigureVo;
import com.wdkj.plugs.model.vo.TestspeedServerUsableTimeVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 在线测速服务器
 *
 * @author zr
 * @date 2024/05/07
 */
@Mapper
public interface TestSpeedServerDao {

    PageList<TestSpeedServerConfigureVo> getPageList(@Param("testSpeedServerConfigureQuery")TestSpeedServerConfigureQuery testSpeedServerConfigureQuery, PageBounds pageBounds);

    void insert(TestSpeedServerConfigure testSpeedServerConfigure);

    void updateByPrimaryKey(TestSpeedServerConfigure testSpeedServerConfigure);

    TestSpeedServerConfigureVo getDetailById(Integer id);

    void insertUsableTime(TestspeedServerUsableTime testspeedServerUsableTime);

    void deleteByUsableTimeByTestspeedServerId(@Param("testspeedServerId")Integer testspeedServerId);

    void deleteByIds(@Param("ids")List<Integer> ids);

    void deleteByUsableTimeByTestspeedServerIds(@Param("testspeedServerIds")List<Integer> testspeedServerIds);

    TestspeedServerUsableTimeVo getTestspeedServerUsableTimeVoByTestspeedServerId(@Param("testspeedServerId")Integer testspeedServerId);

    void updateStatus(@Param("ids")List<Integer> ids, @Param("status")Integer status);

    Integer countTestSpeedServerNumByIdsAndStatus(@Param("ids")List<Integer> ids, @Param("status")Integer status);

    void updateServerCodeById(@Param("id")Integer id, @Param("serverCode")String serverCode);

    List<TestspeedServerUsableTimeVo> findTestspeedServerUsableTimeVo();

    TestSpeedServerConfigureVo getDetailByCode(@Param("code")String code);

    List<TestSpeedServerConfigureVo> findTestSpeedServerConfigureVoByOrgIdAndIp(@Param("serverIp")String serverIp, @Param("orgId")Integer orgId);

    List<TestSpeedServerConfigureVo> findTestSpeedServerConfigureVoByName(@Param("name")String name);


    TestSpeedServerConfigureVo getDefalutTestSpeedServer();

    SysLogo queryLogo();
}
