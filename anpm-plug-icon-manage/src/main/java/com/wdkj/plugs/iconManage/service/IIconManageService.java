package com.wdkj.plugs.iconManage.service;


import com.fasterxml.jackson.core.JsonProcessingException;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.model.bo.IconManageQuery;
import com.wdkj.plugs.model.bo.LegalResourcePoolQuery;
import com.wdkj.plugs.model.bo.TecentHistorySubmit;
import com.wdkj.plugs.model.po.IconManage;
import com.wdkj.plugs.model.po.IconManageConfigure;
import com.wdkj.plugs.model.po.IllegalAccessAlarmProcessRecords;
import com.wdkj.plugs.model.po.LegalResourcePool;
import com.wdkj.plugs.model.to.FaultLinkRouteResult;
import com.wdkj.plugs.model.vo.*;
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
public interface IIconManageService {


    PageList<IconManageVo> getPageList(IconManageQuery iconManageQuery);

    Result<?> checkParam(IconManage iconManage);

    Result<?> insert(IconManage iconManage);

    Result<?> update(IconManage iconManage);

    IconManageVo getIconManageVoDetailById(Integer id);

    Result<?> delete(String ids);

    List<IconManageVo> findIconManageVoByType(Integer type,Integer currentSkin);

    IconManageVo getUseStatusIconManageVoByType(Integer type,Integer currentSkin);

    IconManageConfigureVo getIconManageConfigureVoByIconManageId(Integer id,String keywords);

    Result<?> checkParamIconManageConfigure(IconManageConfigure iconManageConfigure);

    Result<?> updateIconManageConfigure(IconManageConfigure iconManageConfigure,HttpServletRequest request) throws ServiceException;

    Result<?> setIconManageUseStatus(Integer id);

    Result<?> deleteIconManageConfigureByIconManageConfigureId(Integer iconManageConfigureId);

    InUseIconManageVo findInUseIconManageConfigureVoByType(Integer type,Integer currentSkin);

    Result<?> deleteIconManageConfigureById(Integer iconManageConfigureId);
}
