package com.wdkj.plugs.allocationlistfields.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.model.bo.BackgroundImageQuery;
import com.wdkj.plugs.model.bo.IconManageQuery;
import com.wdkj.plugs.model.po.AllocationList;
import com.wdkj.plugs.model.po.BackgroundImage;
import com.wdkj.plugs.model.po.IconManage;
import com.wdkj.plugs.model.vo.AllocationListVo;
import com.wdkj.plugs.model.vo.BackgroundImageVo;
import com.wdkj.plugs.model.vo.IconManageVo;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;

public interface IAllocationListFieldsService {



    Result<?> checkParam(AllocationList allocationList);


    AllocationListVo getAllocationListFieldsByKey(String key, Integer userId) throws JsonProcessingException;


    Result<?> update(AllocationList allocationList, Integer userId) throws JsonProcessingException;
}
