package com.wdkj.plugs.pathtopo.utils;

/**
 * @author yuyue
 */

import com.wdkj.plugs.model.vo.VNodesVo;

import java.util.List;

public class CircleNodesUtils {
	private static final int RADIUS_INCREMENT = 50; // 每个圆的半径增量
	private static final int CENTER_X = 0; // 圆心X坐标
	private static final int CENTER_Y = 0; // 圆心Y坐标
	private static final int NODE_COUNT = 8 ;//每一圈的增量
	private static final int ROOT_CIRCLE_COUNT = 8 ;//第一个圈的数量
	private final List<VNodesVo> nodes;

	public CircleNodesUtils(List<VNodesVo> nodes) {
		this.nodes = nodes ;
		calculateNodes();
	}

	private void calculateNodes() {
		int remainingNodes = nodes.size();
		int circleCount = 0;
		int j = 0 ;
		while (remainingNodes > 0) {
			circleCount++;
			int nodesInCurrentCircle = (circleCount - 1) * NODE_COUNT + ROOT_CIRCLE_COUNT;
			if (nodesInCurrentCircle > remainingNodes) {
				nodesInCurrentCircle = remainingNodes;
			}
//			double angleOffset = (circleCount % 2 == 0) ? Math.PI / nodesInCurrentCircle : 0;
			double angleOffset = circleCount * 15 ;
			double angleIncrement = 2 * Math.PI / nodesInCurrentCircle;
			int radius = RADIUS_INCREMENT * circleCount;
			for (int i = 0; i < nodesInCurrentCircle; i++) {
				double angle = i * angleIncrement + angleOffset;
				double x =  CENTER_X + radius * Math.cos(angle);
				double y =  CENTER_Y + radius * Math.sin(angle);
				nodes.get(j).setLocX(x);
				nodes.get(j).setLocY(y);
				j ++ ;
			}
			remainingNodes -= nodesInCurrentCircle;
		}

	}
}


