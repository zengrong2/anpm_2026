package com.wdkj.plugs.dashboard.service;


import java.util.List;

import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.DashboardViewQuery;
import com.wdkj.plugs.model.po.DashboardView;


public interface IDashboardViewService {

	/**
	 * 查询列表
	 */
	List<DashboardView> list(DashboardViewQuery query,User user);

	/**
	 * 保存
	 * @param dashboardView
	 * @param orgIds
	 */
	int save(DashboardView dashboardView, List<Integer> orgIds);


	void saveDashboardComponentByTemplate(DashboardView dashboardView, List<Integer> orgIds);
    
	/**
	 * 更新
	 * @param dashboardView
	 */
	void update(DashboardView dashboardView);
	
	/**
	 * 查询实体
	 * @param id
	 * @return
	 */
	DashboardView getById(Integer id);

    /**
     * 	删除
     * @param ids
     */
	void delete(String ids);

	/**
	 * 排序
	 * @param id
	 * @param sortType
	 * @param user
	 */
	void sort(DashboardView bean, Integer sortType, User user);

	boolean addFlag(Integer orgId,User user);
	
	/**
	 * 查询名称唯一
	 * @param dashboardView
	 * @return
	 */
	boolean isHasName(String name, Integer id, Integer orgId);

	/**
	 * 查询视图模板列表
	 * @return
	 */
	List<DashboardView> findTemplateList();

	void saveDashboardComponentByUrlView(DashboardView dashboardView);
}
