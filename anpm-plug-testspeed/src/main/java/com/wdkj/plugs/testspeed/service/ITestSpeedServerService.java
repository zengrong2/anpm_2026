package com.wdkj.plugs.testspeed.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.TestSpeedServerConfigureQuery;
import com.wdkj.plugs.model.po.SysLogo;
import com.wdkj.plugs.model.po.TestSpeedServerConfigure;
import com.wdkj.plugs.model.vo.TestSpeedServerConfigureVo;

import jakarta.servlet.http.HttpServletRequest;

public interface ITestSpeedServerService {

    PageList<TestSpeedServerConfigureVo> getPageList(TestSpeedServerConfigureQuery testSpeedServerConfigureQuery);

    Result<?> checkParam(TestSpeedServerConfigure testSpeedServerConfigure);

    Result<?> insert(TestSpeedServerConfigure testSpeedServerConfigure, HttpServletRequest request,Integer userId);

    Result<?> update(TestSpeedServerConfigure testSpeedServerConfigure, HttpServletRequest request);

    Result<?> delete(String ids);

    TestSpeedServerConfigureVo getTestSpeedServerConfigureVoById(Integer id);

    void updateStatus(String ids, Integer status);

    Result<?> checkTestspeedServerStatus(String ids, Integer status);

    SysLogo queryLogo(Object isFirst);
}
