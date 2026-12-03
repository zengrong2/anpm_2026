package com.wdkj.plugs.iconManage.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.model.bo.BackgroundImageQuery;
import com.wdkj.plugs.model.bo.IconManageQuery;
import com.wdkj.plugs.model.po.BackgroundImage;
import com.wdkj.plugs.model.po.IconManage;
import com.wdkj.plugs.model.vo.BackgroundImageVo;
import com.wdkj.plugs.model.vo.IconManageVo;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;

public interface IBackgroundImageService {


    PageList<BackgroundImageVo> getPageList(BackgroundImageQuery iconManageQuery);

    Result<?> checkParam(BackgroundImage iconManage);

    Result<?> insert(BackgroundImage iconManage, HttpServletRequest request) throws ServiceException;

    Result<?> update(BackgroundImage iconManage,HttpServletRequest request)throws ServiceException;

    BackgroundImageVo getDetailById(Integer id);

    Result<?> delete(String ids);

    List<BackgroundImageVo> findBackgroundImageVo();

}
