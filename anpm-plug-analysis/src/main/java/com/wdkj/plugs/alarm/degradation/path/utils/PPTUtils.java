package com.wdkj.plugs.alarm.degradation.path.utils;

import com.wdkj.plugs.model.bo.analysis.CaseData;
import com.wdkj.plugs.model.bo.analysis.ImageConfigData;
import com.wdkj.plugs.model.bo.analysis.TableData;
import com.wdkj.plugs.utils.language.LanguageUnits;
import org.apache.poi.sl.usermodel.PictureData;
import org.apache.poi.sl.usermodel.TableCell;
import org.apache.poi.util.IOUtils;
import org.apache.poi.xslf.usermodel.*;
import org.apache.poi.xwpf.usermodel.XWPFDocument;

import java.awt.*;
import java.beans.BeanInfo;
import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * @author yuyue
 */
public class PPTUtils {
	public static void imageToPPT(XMLSlideShow ppt,ImageConfigData config,Map<String,String> pathMap){
		try{
			for (String key : pathMap.keySet()) {
				int slideIndex = -1;
				double x = 0 ,y = 0;
				//获取幻灯片位置及定位
				int i = 0 ;
				for (XSLFSlide slide : ppt.getSlides()) {
					// 遍历幻灯片中的形状
					for (XSLFShape shape : slide.getShapes()) {
						// 判断形状是否为文本框
						if (shape instanceof XSLFTextShape) {
							XSLFTextShape textShape = (XSLFTextShape) shape;
							String text = textShape.getText();
							if(text!=null){
								text = text.trim();
							}
							// 判断文本框的名称或索引以确定要替换的文本框
							if (text!=null && text.equals(key)) {
								// 替换文本框内容
								slideIndex = i ;
								x = textShape.getAnchor().getX();
								y = textShape.getAnchor().getY();
								textShape.clearText(); // 清空原有内容
								slide.removeShape(shape);
								break ;
							}
						}
					}
					i ++ ;
				}
				if(slideIndex == -1){
					continue;
				}
				//获取查询到的幻灯片
				XSLFSlide slide = ppt.getSlides().get(slideIndex);
				File imageFile = new File(pathMap.get(key));
				byte[] pictureData = IOUtils.toByteArray(new FileInputStream(imageFile));
				XSLFPictureData pictureIndex = ppt.addPicture(pictureData, PictureData.PictureType.JPEG);
				XSLFPictureShape picture = slide.createPicture(pictureIndex);
				picture.setAnchor(new Rectangle((int)x, (int)y, (int) config.getWidth(), (int) config.getHeight()));
			}
		}catch ( Exception e){
			e.printStackTrace();
		}
	}
	public static void addTable(List<TableData> wordTableDataList , XMLSlideShow ppt){
		try{
			for (TableData wordTableData : wordTableDataList) {
				int slideIndex = -1;
				double x = 0 ,y = 0;
				//获取幻灯片位置及定位
				int i = 0 ;
				for (XSLFSlide slide : ppt.getSlides()) {
					// 遍历幻灯片中的形状
					for (XSLFShape shape : slide.getShapes()) {
						// 判断形状是否为文本框
						if (shape instanceof XSLFTextShape) {
							XSLFTextShape textShape = (XSLFTextShape) shape;
							String text = textShape.getText();
							if(text!=null){
								text = text.trim();
							}
							// 判断文本框的名称或索引以确定要替换的文本框
							if (text!=null && text.equals(wordTableData.getKey())) {
								// 替换文本框内容
								slideIndex = i ;
								x = textShape.getAnchor().getX();
								y = textShape.getAnchor().getY();
								textShape.clearText(); // 清空原有内容
								slide.removeShape(shape);
								break ;
							}
						}
					}
					i ++ ;
				}
				if(slideIndex == -1){
					continue;
				}
				//获取查询到的幻灯片
				XSLFSlide slide = ppt.getSlides().get(slideIndex);
				// 设置表格的位置和大小
				int width = 1200; // 表格宽度
				int height = 20; // 表格高度
				// 根据条件设置不同的宽度
//				if ("dialTaskInfoTable".equals(wordTableData.getKey()) || "repeatTaskInfoTable".equals(wordTableData.getKey())) {
//					width = 5000; // 设置特定表格的宽度
//				}
				Rectangle rect = new Rectangle((int)x, (int) y, width, height);
				Rectangle newTableRect = new Rectangle((int)x, 100, width, height);
				// 创建表格对象
				List<XSLFTable> tableList = new ArrayList<>();
				int curTableIndex = 0 ;
				XSLFTable table = slide.createTable();
				tableList.add(table);
				table.setAnchor(rect);
				//创建首行
				XSLFTableRow firstRow = table.addRow();
				firstRow.setHeight(10);
				for (int col = 0; col < wordTableData.getHeadList().size(); col++) {
					XSLFTableCell cell = firstRow.addCell();
					cell.setText(wordTableData.getHeadList().get(col));
					cell.setFillColor(new Color(85, 141, 212)); // 设置背景颜色为 RGB (85, 141, 212),对应模板中的第一行title行颜色
					cell.getTextParagraphs().get(0).getTextRuns().get(0).setFontColor(Color.WHITE); // 设置文字颜色为白色
					handleCell(cell);
				}
				int tableIndex = 3 ;
				int rowIndex = 0;
				for (Object item : wordTableData.getDataList()) {
					//获取类
					Class<?> clazz = item.getClass();
					//获取item字段
					Field[] fields = item.getClass().getDeclaredFields();
					//创建行
					XSLFTableRow row = tableList.get(curTableIndex).addRow();
					//循环获取vo类的属性
					for (Field field : fields) {
						//获取当前field的属性描述器
						BeanInfo beanInfo = Introspector.getBeanInfo(clazz);
						PropertyDescriptor[] descriptors = beanInfo.getPropertyDescriptors();
						// 或者查找特定属性
						PropertyDescriptor descriptor = null;
						for (PropertyDescriptor pd : descriptors) {
							if (pd.getName().equals(field.getName())) {
								descriptor = pd;
							}
						}
						//获取field字段的get方法
						Method readMethod = descriptor.getReadMethod();
						//执行get方法并填充到表格中
						XSLFTableCell cell = row.addCell();
						cell.setText(String.valueOf(readMethod.invoke(item)));
						handleCell(cell);
					}
					tableIndex ++ ;
					rowIndex++;
					if(tableIndex == 9 && tableIndex < wordTableData.getDataList().size()-1){
						//创建新的幻灯片
						XSLFSlide newSlide = ppt.createSlide();
						curTableIndex ++ ;
						ppt.setSlideOrder(newSlide,slideIndex+curTableIndex);
						XSLFTable newTable = newSlide.createTable();
						tableList.add(newTable);
						newTable.setAnchor(newTableRect);
						tableIndex = 0 ;
					}
					// 设置交替行的背景颜色
					if (rowIndex % 2 == 0) {
						for (XSLFTableCell cell : row.getCells()) {
							cell.setFillColor(new Color(243, 248, 255)); // 设置背景颜色为 RGB (243, 248, 255),对应模板中的颜色
						}
					} else {
						for (XSLFTableCell cell : row.getCells()) {
							cell.setFillColor(new Color(255, 255, 255)); // 设置为白色背景

						}
					}
				}
				Locale locale = LanguageUnits.getLocale();
				// 针对不同表格设置不同的单元格宽度
				int size = "zh".equals(locale.getLanguage()) ? 22 : 8 ;
				if ("repeatTaskInfoTable".equals(wordTableData.getKey())
						|| "specialTaskInfoTable".equals(wordTableData.getKey())){
					 size = "zh".equals(locale.getLanguage()) ? 30 : 12 ;
				}
				if ("specialTaskInfoTable".equals(wordTableData.getKey())){
					 size = "zh".equals(locale.getLanguage()) ? 34 : 12 ;
				}
				if ("dialTaskInfoTable".equals(wordTableData.getKey()) ){
					size = "zh".equals(locale.getLanguage()) ? 28 : 12 ;
				}
				if ("specialFlowTop10".equals(wordTableData.getKey()) ){
					size = "zh".equals(locale.getLanguage()) ? 26 : 12 ;
				}
				if ("repeatBrokenTop10 ".equals(wordTableData.getKey())){
					size = "zh".equals(locale.getLanguage()) ? 30 : 12 ;
				}
				if ("repeatCompoundTop10 ".equals(wordTableData.getKey()) ){
					size = "zh".equals(locale.getLanguage()) ? 24 : 12 ;
				}
				if ("repeatDelayTop10".equals(wordTableData.getKey())){
					size = "zh".equals(locale.getLanguage()) ? 26 : 12 ;
				}
				for (XSLFTable tables : tableList) {
					for (int j = 0; j < tables.getNumberOfRows(); j++) {
						tables.setRowHeight(j,20);
					}
					for (int j = 0; j < tables.getNumberOfColumns(); j++) {
						String a = wordTableData.getHeadList().get(j);
						int widthCount = 4 ;
						if(a.length() > widthCount){
							widthCount = a.length();
						}

                        switch (a) {
                            case "优化建议":
                            case "SSID":
                                widthCount = 10;
                                break;
                            case "说明":
                            case "特征（和房间号）":
                                widthCount = 15;
                                break;
                            case "链路":
                            case "时间":
                            case "拥塞时长":
                            case "分组":
                            case "目标名称":
                                widthCount = 7;
                                break;
                            case "影响目标数":
                            case "关联故障数":
                                widthCount = 4;
                                size = 18;
                                break;
                            case "序号":
                                widthCount = 2;
                                break;
                            case "Org":
                                widthCount = 15;
                                break;
                            case "Group":
                                widthCount = 10;
                                break;
                            case "ISP":
                                widthCount = 8;
                                break;
                            case "LL name":
                                widthCount = 14;
                                break;
                            case "Illustrate":
                            case "Local IP":
                            case "Remote IP":
                            case "Interrupt Duration":
                                widthCount = 12;
                                break;
                            case "Link":
                            case "Time":
                                widthCount = 24;
                                break;
                            case "No.":
                                widthCount = 6;
                                break;
                        }
						tables.setColumnWidth(j,widthCount * size);
					}
				}

			}
			// 保存修改后的 PPT 文件
//			FileOutputStream out = new FileOutputStream(targetPath);
//			ppt.write(out);
//			out.close();
		}catch ( Exception e){
			e.printStackTrace();
		}
	}

	private static void handleCell(XSLFTableCell cell) {
		for (XSLFTextParagraph paragraph : cell.getTextParagraphs()) {
			for (XSLFTextRun run : paragraph.getTextRuns()) {
				run.setFontSize(12.0);
				run.setBold(false);
			}
		}
		cell.setBorderColor(TableCell.BorderEdge.top,new Color(162,177,196));
		cell.setBorderColor(TableCell.BorderEdge.bottom, new Color(162,177,196));
		cell.setBorderColor(TableCell.BorderEdge.left, new Color(162,177,196));
		cell.setBorderColor(TableCell.BorderEdge.right, new Color(162,177,196));
	}

	public static void replaceText(XMLSlideShow ppt, Map<String, Object> replaceMap) {
		try{
			for (XSLFSlide slide : ppt.getSlides()) {
				for (XSLFShape shape : slide.getShapes()) {
					boolean setColor = false ;
					// 判断形状是否为文本框
					if (shape instanceof XSLFTextShape) {
						XSLFTextShape textShape = (XSLFTextShape) shape;
						double fontSize = 12 ;
						String fontName = "Arial" ;
						for (XSLFTextParagraph textParagraph : textShape.getTextParagraphs()) {
							for (XSLFTextRun run : textParagraph.getTextRuns()) {
								// Get the font size and name of the current text run
								fontSize = run.getFontSize();
								fontName = run.getFontFamily();
								break ;
							}
							break ;
						}
						String text = textShape.getText();
						boolean replace = false ;
						for (String key : replaceMap.keySet()) {
							if(text.contains(key)){
								setColor = key.equals("orgName") ;
								replace = true ;
								text = text.replace(key,replaceMap.get(key).toString());
							}
						}
						if(replace) {
							textShape.setText(text);
							for (XSLFTextParagraph textParagraph : textShape.getTextParagraphs()) {
								for (XSLFTextRun run : textParagraph.getTextRuns()) {
									// Get the font size and name of the current text run
									run.setFontSize(fontSize);
									run.setFontFamily(fontName);
								}
							}
						}
						if(setColor){
							setColor(textShape);
						}
					}
				}
			}
		} catch (Exception e){
			e.printStackTrace();
		}
	}

	private static void setColor(XSLFTextShape textShape) {
		// 获取文本形状的文本列表
		List<XSLFTextParagraph> paragraphs = textShape.getTextParagraphs();

		// 遍历每个文本段落
		for (XSLFTextParagraph paragraph : paragraphs) {
			// 获取段落中的文本区域列表
			List<XSLFTextRun> textRuns = paragraph.getTextRuns();

			// 遍历每个文本区域
			for (XSLFTextRun textRun : textRuns) {
				// 设置字体颜色为红色
				textRun.setFontColor(Color.white);
				textRun.setFontSize(40.0);
			}
		}
	}

	public static void addCaseData(XMLSlideShow ppt, List<CaseData> delayCaseDataList, String key, String type, ImageConfigData alarmConfig,ImageConfigData alarmFlowConfig ) {
		try{
			int index = -1;
			for (XSLFSlide slide : ppt.getSlides()) {
				for (XSLFShape shape : slide.getShapes()) {
					// 判断形状是否为文本框
					if (shape instanceof XSLFTextShape) {
						XSLFTextShape textShape = (XSLFTextShape) shape;
						String text = textShape.getText();
						if(text.contains(key)){
							index = slide.getSlideNumber()-1;
							textShape.clearText();
							break ;
						}
					}
				}
			}
			if(index == -1){
				return ;
			}
			XSLFSlide slide = ppt.getSlides().get(index);
			int i = 0 ;
			if(delayCaseDataList.size() == 0){
				ppt.removeSlide(index);
				return ;
			}
			for (CaseData caseData : delayCaseDataList) {
				ImageConfigData config = alarmConfig;
				if(caseData.getType() == 1){
					config = alarmFlowConfig;
				}
				i++;
				XSLFTextBox text = slide.createTextBox();
				text.setAnchor(new Rectangle(50, 50, 800, 1));
				XSLFTextParagraph tp = text.addNewTextParagraph();
				XSLFTextRun textRun = tp.addNewTextRun();
				textRun.setText(caseData.getTopDesc());
				tp.addLineBreak();
				textRun = tp.addNewTextRun();
				tp.addLineBreak();
				textRun.setText(caseData.getDesc());
				textRun = tp.addNewTextRun();
				textRun.setText(caseData.getLastDesc());
				//插入图片
				File imageFile = new File(caseData.getImgPath());
				byte[] pictureData = IOUtils.toByteArray(new FileInputStream(imageFile));
				XSLFPictureData pictureIndex = ppt.addPicture(pictureData, PictureData.PictureType.JPEG);
				XSLFPictureShape picture = slide.createPicture(pictureIndex);
				picture.setAnchor(new Rectangle(caseData.getType() == 1 ? 50 : 50, 200, (int)config.getWidth(), (int)config.getHeight()));
				if(i < delayCaseDataList.size()){
					//创建新的幻灯片
					slide = ppt.createSlide();
					ppt.setSlideOrder(slide,index + i);
				}
			}
		} catch (Exception e){
			e.printStackTrace();
		}

	}
}
