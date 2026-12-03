package com.wdkj.plugs.messageservemail.service.impl;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.messageservemail.dao.DingDingDao;
import com.wdkj.plugs.messageservemail.service.IServeDingDingService;
import com.wdkj.plugs.model.po.ServeDingDing;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.string.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;


/**
 * @class: DingDingServiceImpl
 * @description: 钉钉服务逻辑实现
 * @author: lh
 * @create: 2023-02-08 14:37
 **/

@Service
public class DingDingServiceImpl implements IServeDingDingService {
	@Autowired
	private LocaleMessage localeMessage;

    @Autowired
    private DingDingDao dingDingDao;

    @Override
    public PageList<ServeDingDing> list(List<Integer> orgIds, Integer creatorId, String keyWords, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        return dingDingDao.list(orgIds,creatorId,keyWords,pageBounds);
    }

    @Override
    public int save(ServeDingDing dingDing) throws Exception{

        //数据校验
        validatedData(dingDing);

        //数据添加
        return dingDingDao.addServeDingDing(dingDing);
    }

    @Override
    public int update(ServeDingDing dingDing) {

        ServeDingDing serveDingDing = dingDingDao.getServeDingDingById(dingDing.getId());
        if (serveDingDing == null){
            throw new ParamException(localeMessage.getMessage("messageServemail.TDHBD"));
        }

        //数据校验
        validatedData(dingDing);

        //数据添加
        return dingDingDao.update(dingDing);
    }

    @Override
    public int delete(Integer[] ids) {
        return dingDingDao.delete(ids);
    }

    @Override
    public ServeDingDing getServeDingDing(Integer id) {
        return dingDingDao.getServeDingDingById(id);
    }


    /**
         * 数据校验
     * @param dingDing
     */
    private void validatedData(ServeDingDing dingDing){
        //校验手机号
        if (!StringUtils.isEmpty(dingDing.getTestPhone())){
            Boolean phone = CheckUtil.validatedPhone(dingDing.getTestPhone());
            if (!phone){
                throw new ParamException(localeMessage.getMessage("messageServemail.TTMNII"));
            }
        }
        if(dingDing.getOrgId() == null) {
        	throw new ParamException(localeMessage.getMessage("messageServemail.orgIdCannotBe"));
        }
        if(dingDing.getAgentId() == null) {
        	throw new ParamException(localeMessage.getMessage("messageServemail.agentIdCannot"));
        }
        if(StringUtils.isEmpty(dingDing.getAppKey())) {
        	throw new ParamException(localeMessage.getMessage("messageServemail.appKeyCannot"));
        }
        if(StringUtils.isEmpty(dingDing.getAppSecret())) {
        	throw new ParamException(localeMessage.getMessage("messageServemail.ACBE"));
        }
        if(dingDing.getId()==null) {//新增
        	List<ServeDingDing> ddList = dingDingDao.getServeDingDingByOrOrgId(dingDing.getOrgId());
        	if(ddList.size()>0) {
        		throw new ParamException(localeMessage.getMessage("messageServemail.DSAEUTOACBA"));
        	}
        }else {
        	
        }
    }
}
