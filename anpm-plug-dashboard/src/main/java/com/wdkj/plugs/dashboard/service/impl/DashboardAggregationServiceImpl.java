package com.wdkj.plugs.dashboard.service.impl;


import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.dashboard.dao.IDashboardAggregationDao;
import com.wdkj.plugs.dashboard.service.IDashboardAggregationService;
import com.wdkj.plugs.model.po.DashboardAggregation;
import com.wdkj.plugs.model.vo.VDashboardAggregation;
import com.wdkj.plugs.utils.enu.MessageEnum;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;

@Service
public class DashboardAggregationServiceImpl implements IDashboardAggregationService {

	@Autowired
	private IDashboardAggregationDao dashboardAggregationDao;

	@Override
	public List<VDashboardAggregation> list(Integer viewId) {
		return dashboardAggregationDao.getListByViewId(viewId);
	}

	public boolean isHasName(List<DashboardAggregation> dashboardAggregationArr) {
		List<VDashboardAggregation> list = null;
		for (DashboardAggregation dashboardAggregation : dashboardAggregationArr) {
			if (dashboardAggregation.getId() == null) //新增时查询
			{
				list = dashboardAggregationDao.getListByName(dashboardAggregation.getName(), null, dashboardAggregation.getComponentId());
			} else {//修改时查询
				list = dashboardAggregationDao.getListByName(dashboardAggregation.getName(), dashboardAggregation.getId(), dashboardAggregation.getComponentId());
			}
			if (list.size() > 0) {
				return true;
			}
		}
		return false;
	}

	@Transactional(rollbackFor = Exception.class)
	@Override
	public Result<?> save(User user, List<DashboardAggregation> componentArr, Integer viewId) {
		//获取视图id,先删除视图下面的构件，再保存
		dashboardAggregationDao.deleteByViewId(viewId);
		//验证名称是否重复
		if (componentArr.size() > 0) {
			boolean isHasName = isHasName(componentArr);
			if (isHasName) {
				return new Result<>(MessageEnum.FAIL, MessageEnum.NAME_REPEAT.lable());
			}
		}
		for (DashboardAggregation bean : componentArr) {
			bean.setComponentId(viewId);
			bean.setCode(System.currentTimeMillis() + "");
			bean.setCreateTime(new Date());
			dashboardAggregationDao.insert(bean);
		}
		return new Result<>(MessageEnum.SUCCESS);
	}

	@Transactional(rollbackFor = Exception.class)
	@Override
	public void save(DashboardAggregation dashboardAggregation) {
		dashboardAggregation.setCode(System.currentTimeMillis() + "");
		dashboardAggregation.setCreateTime(new Date());
		dashboardAggregationDao.insert(dashboardAggregation);
	}

	@Override
	public DashboardAggregation getById(String id) {
		return dashboardAggregationDao.selectByPrimaryKey(id);
	}

	@Transactional(rollbackFor = Exception.class)
	@Override
	public Result<?> update(List<DashboardAggregation> dashboardAggregationArr) {
		for (DashboardAggregation bean : dashboardAggregationArr) {
			if (bean.getId() == null) {
				return new Result<>(MessageEnum.FAIL, "pamarm id not null");
			}
			bean = dashboardAggregationDao.selectByPrimaryKey(bean.getId());
			if (bean == null) {
				return new Result<>(MessageEnum.FAIL, MessageEnum.DATA_IS_DELETE.lable());
			}
		}
		//验证名称是否重复
		boolean isHasName = isHasName(dashboardAggregationArr);
		if (isHasName) {
			return new Result<>(MessageEnum.FAIL, MessageEnum.NAME_REPEAT.lable());
		}
		for (DashboardAggregation bean : dashboardAggregationArr) {
			dashboardAggregationDao.updateByPrimaryKeySelective(bean);
		}
		return new Result<>(MessageEnum.SUCCESS);
	}


	@Transactional(rollbackFor = Exception.class)
	@Override
	public void update(DashboardAggregation dashboardAggregation) {
		dashboardAggregationDao.updateByPrimaryKeySelective(dashboardAggregation);
	}

	@Transactional(rollbackFor = Exception.class)
	@Override
	public void delete(String id) {
		dashboardAggregationDao.deleteByPrimaryKey(id);
	}


	@Override
	public void delete(List<String> ids) {
		dashboardAggregationDao.deleteByIds(ids);
	}

	@Override
	public List<DashboardAggregation> findAggregationByComponentIds(List<Integer> componentIds) {
		return dashboardAggregationDao.findAggregationByComponentIds(componentIds);
	}
}
