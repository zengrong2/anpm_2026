package com.wdkj.plugs.alarm.list.service.impl;

import java.io.PrintWriter;
import java.util.Iterator;
import java.util.Objects;
import java.util.Vector;

import jakarta.servlet.http.HttpServletResponse;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.util.Assert;

import com.wdkj.plugs.alarm.list.service.FaultSSEService;

@Service
public class FaultSSEServiceImpl implements FaultSSEService {
	protected static final Logger logger = LoggerFactory.getLogger(FaultSSEServiceImpl.class);
	
	/**
	 * 事件订阅流对象列表
	 */
	private final Vector<HttpServletResponse> EventStreams;
	
	public FaultSSEServiceImpl() {
		super();
		this.EventStreams = new Vector<HttpServletResponse>();
	}

	@Override
	public void addEventStream(HttpServletResponse response) {
		Assert.notNull(response, "Response stream object cannot be empty.");
		logger.info("Increase EventStream - {}.", response.hashCode());
		this.EventStreams.add(response);
	}

	@Override
	public synchronized void removeErrorResponse() {
		Iterator<HttpServletResponse> eventStreamIters = this.EventStreams.iterator();
		if (eventStreamIters.hasNext()) {
			PrintWriter printWriter;
			while (eventStreamIters.hasNext()) {
				try {
					printWriter = eventStreamIters.next().getWriter();
					if(Objects.isNull(printWriter)) {
						eventStreamIters.remove();
						continue;
					} else if(printWriter.checkError()) {
						eventStreamIters.remove();
						printWriter.close();
						continue;
					}
				} catch (Exception e) {
					// e.printStackTrace();
					logger.error(e.getMessage()/* , e */);
					eventStreamIters.remove();
				}
			}
			printWriter = null;
		}
	}
	
	@Override
	public synchronized int transmitData(String text) {
		this.removeErrorResponse();
		int sendCount = 0;
		Iterator<HttpServletResponse> eventStreamIters = this.EventStreams.iterator();
		if (eventStreamIters.hasNext()) {
			final boolean isNotes = StringUtils.isEmpty(text);
			if (isNotes) {
				logger.debug("SSE EventStream notes.");
			} else {
				logger.info("SSE EventStream data: {}.", text);
			}
			HttpServletResponse response;
			PrintWriter printWriter;
			while (eventStreamIters.hasNext()) {
				try {
					response = eventStreamIters.next();
					printWriter = response.getWriter();
					if(Objects.isNull(printWriter) || printWriter.checkError()) {
						continue;
					}
					//printWriter.write("id:1\n");
					//printWriter.write("event:text\n");
					if (isNotes) {
						logger.debug("SSE - Stream[{}]: Server active link refresh.", response.hashCode());
						printWriter.write(": Server active link refresh\n\n");
					} else {
						logger.info("SSE - Stream[{}]: {}.", response.hashCode(), text);
						printWriter.write("data:" + text + "\n\n");
					}
					printWriter.flush();
					sendCount++;
				} catch (Exception e) {
					e.printStackTrace();
					logger.error(e.getMessage(), e);
				}
			}
			printWriter = null;
			response = null;
		}
		return sendCount;
	}

	/**
	 * 循环由服务器主动刷新活动链路，同时清理失效链路
	 */
	@Scheduled(initialDelay = 0, fixedDelay = 24 * 1000L)
	public void run() {
		this.transmitData(null);
	}

}
