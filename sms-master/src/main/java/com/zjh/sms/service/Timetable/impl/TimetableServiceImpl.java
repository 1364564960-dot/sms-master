package com.zjh.sms.service.Timetable.impl;

import com.zjh.sms.dao.CourseInfo.CourseInfoMapper;
import com.zjh.sms.dao.TeacherCourse.TeacherCourseMapper;
import com.zjh.sms.dao.Timetable.TimetableMapper;
import com.zjh.sms.dao.User.StudentMapper;
import com.zjh.sms.dao.User.TeacherMapper;
import com.zjh.sms.dao.WeekCourse.WeekCourseMapper;
import com.zjh.sms.domain.CourseInfo;
import com.zjh.sms.domain.TeacherCourse;
import com.zjh.sms.domain.WeekCourse;
import com.zjh.sms.dto.Timetable;
import com.zjh.sms.dto.User;
import com.zjh.sms.service.Timetable.TimetableService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.lang.reflect.Array;
import java.util.*;

/**
 * Description
 * Author: zjh
 * Date2020/4/7 14:17
 **/
@Service
public class TimetableServiceImpl implements TimetableService {

  @Resource
  private TimetableMapper timetableMapper;
  @Resource
  private StudentMapper studentMapper;
  @Resource
  private WeekCourseMapper weekCourseMapper;
  @Resource
  private TeacherCourseMapper teacherCourseMapper;
  @Resource
  private CourseInfoMapper courseInfoMapper;

  @Override
  @Transactional
  public void add(List<WeekCourse> list) {
    if (list == null || list.isEmpty()) return;

    Map<String, Object> condition = new HashMap<>();
    condition.put("profession", list.get(0).getProfession());
    condition.put("grade", list.get(0).getGrade());
    condition.put("year", list.get(0).getYear());
    condition.put("term", list.get(0).getTerm());

    // 获取原本课程表信息（数据库中已存在的行）
    List<Timetable> timeTableList = timetableMapper.getTimetable(condition);
    List<Integer> existingWeekIds = new ArrayList<>();
    for (Timetable timetable : timeTableList) {
      existingWeekIds.add(timetable.getWeekId());
    }
    // 排序，确保按顺序匹配（ID较小的对应第一节，较大的对应后面）
    Collections.sort(existingWeekIds);

    // 遍历前端提交的所有行（通常是10行）
    for (int i = 0; i < list.size(); i++) {
      WeekCourse weekCourse = list.get(i);
      dealWeek(weekCourse); // 空值保护

      if (i < existingWeekIds.size()) {
        // 【情况1：更新】如果当前行在数据库里有对应的旧ID，则更新
        weekCourse.setId(existingWeekIds.get(i));
        weekCourseMapper.update(weekCourse);
      } else {
        // 【情况2：新增】如果当前行超出了数据库已有的行数，则作为新数据插入
        // 1. 先插入 week 表
        weekCourseMapper.add(weekCourse);

        // 2. 再插入 timetable 关联表
        Timetable timetable = new Timetable();
        // 注意：这里依赖 weekCourseMapper.add 后自动回填 ID
        timetable.setWeekId(weekCourse.getId());
        timetable.setProfession(weekCourse.getProfession());
        timetable.setGrade(weekCourse.getGrade());
        timetable.setYear(weekCourse.getYear());
        timetable.setTerm(weekCourse.getTerm());
        timetableMapper.add(timetable);
      }
    }
  }

  // 确保WeekCourse对象的各个属性不为null，避免前端或处理逻辑报错
  private void dealWeek(WeekCourse weekCourse) {
    if (weekCourse.getMonday() == null || weekCourse.getMonday().equals("")) {
      weekCourse.setMonday("一");
    }
    if (weekCourse.getTuesday() == null || weekCourse.getTuesday().equals("")) {
      weekCourse.setTuesday("一");
    }
    if (weekCourse.getWednesday() == null || weekCourse.getWednesday().equals("")) {
      weekCourse.setWednesday("一");
    }
    if (weekCourse.getThursday() == null || weekCourse.getThursday().equals("")) {
      weekCourse.setThursday("一");
    }
    if (weekCourse.getFriday() == null || weekCourse.getFriday().equals("")) {
      weekCourse.setFriday("一");
    }
    if (weekCourse.getSaturday() == null || weekCourse.getSaturday().equals("")) {
      weekCourse.setSaturday("一");
    }
    if (weekCourse.getSunday() == null || weekCourse.getSunday().equals("")) {
      weekCourse.setSunday("一");
    }
  }

  @Override
  public List<WeekCourse> getTimetable(Map<String, Object> condition) {
    int num = timetableMapper.checkCount(condition);
    List<WeekCourse> list = new ArrayList<>();

    // 如果数据库完全没数据，初始化10条空数据
    if (num == 0) {
      for (int i = 1; i < 11; i++) {
        WeekCourse week = new WeekCourse();
        dealWeek(week);
        list.add(week);
      }
    } else {
      // 数据库有数据，先查出来
      list = weekCourseMapper.getWeekCourse(condition);

      // 【补齐逻辑】：如果查出来的数据不足10条，强制补齐到10条
      while (list.size() < 10) {
        WeekCourse week = new WeekCourse();
        dealWeek(week);
        list.add(week);
      }

      // 处理每一条数据
      dealMethod(list, condition);
    }
    return list;
  }

  private void dealMethod (List<WeekCourse> list, Map<String, Object> condition) {
    for (WeekCourse weekCourse : list) {
      // 先进行空值检查
      dealWeek(weekCourse);

      Map<String, Object> map = new HashMap<>();
      map.put("profession", condition.get("profession").toString());
      map.put("week", condition.get("week").toString());

      map.put("name", weekCourse.getMonday().toString());
      weekCourse.setMonday(dealCourseInfo(map));

      map.put("name", weekCourse.getTuesday().toString());
      weekCourse.setTuesday(dealCourseInfo(map));

      map.put("name", weekCourse.getWednesday().toString());
      weekCourse.setWednesday(dealCourseInfo(map));

      map.put("name", weekCourse.getThursday().toString());
      weekCourse.setThursday(dealCourseInfo(map));

      map.put("name", weekCourse.getFriday().toString());
      weekCourse.setFriday(dealCourseInfo(map));

      map.put("name", weekCourse.getSaturday().toString());
      weekCourse.setSaturday(dealCourseInfo(map));

      map.put("name", weekCourse.getSunday().toString());
      weekCourse.setSunday(dealCourseInfo(map));
    }
  }

  private String dealCourseInfo (Map<String, Object> map) {
    CourseInfo courseInfo = courseInfoMapper.getInfo(map);
    if (courseInfo != null) {
      int start = courseInfo.getStart();
      int end = courseInfo.getEnd();
      int content = Integer.parseInt(map.get("week").toString());
      if (content < start || content > end) {
        return "一";
      }
    }
    Object nameObj = map.get("name");
    return nameObj != null ? nameObj.toString() : "一";
  }

  @Override
  public List<WeekCourse> getTimetableByStudent(Map<String, Object> condition) {
    User user = studentMapper.getStudentById(condition.get("studentName").toString());
    Map<String, Object> oldMap = new HashMap<>();
    oldMap.put("profession", user.getProfession());
    oldMap.put("grade", user.getGrade());
    oldMap.put("year", condition.get("year"));
    oldMap.put("term", condition.get("term"));
    oldMap.put("week", condition.get("week"));

    List<WeekCourse> list = weekCourseMapper.getWeekCourse(oldMap);

    // 【补齐逻辑】：学生端也补齐
    while (list.size() < 10) {
      WeekCourse week = new WeekCourse();
      dealWeek(week);
      list.add(week);
    }

    dealMethod(list, oldMap);
    return list;
  }

  @Override
  public List<WeekCourse> getTimetableByTeacher(Map<String, Object> condition) {
    List<TeacherCourse> list = teacherCourseMapper.getCourseListById(condition.get("teacherId").toString());
    List<WeekCourse> newList = new ArrayList<>();

    for (int i = 1; i < 11; i++) {
      WeekCourse week = new WeekCourse();
      dealWeek(week);
      newList.add(week);
    }

    for (TeacherCourse teacherCourse : list) {
      Map<String, Object> map = new HashMap<>();
      map.put("profession", teacherCourse.getProfession());
      map.put("grade", teacherCourse.getGrade());
      map.put("term", teacherCourse.getTerm());
      map.put("week", condition.get("week"));

      List<WeekCourse> weekCourseList = weekCourseMapper.getWeekCourse(map);

      // 【补齐逻辑】：教师端也补齐
      while (weekCourseList.size() < 10) {
        WeekCourse wc = new WeekCourse();
        dealWeek(wc);
        weekCourseList.add(wc);
      }
      dealMethod(weekCourseList, map);

      for (int i = 0; i < 10 && i < weekCourseList.size(); i++) {
        WeekCourse weekCourse = dealWeekCourse(newList.get(i), weekCourseList.get(i), teacherCourse.getName());
        newList.set(i, weekCourse);
      }
    }
    return newList;
  }

  @Override
  public void updateCourseInfo(CourseInfo courseInfo) {
    courseInfoMapper.updateCourseInfo(courseInfo);
  }


  private WeekCourse dealWeekCourse(WeekCourse newWeek, WeekCourse oldWeek, String name) {
    if (name.equals(oldWeek.getMonday())) {
      newWeek.setMonday(oldWeek.getMonday());
    }
    if (name.equals(oldWeek.getTuesday())) {
      newWeek.setTuesday(oldWeek.getTuesday());
    }
    if (name.equals(oldWeek.getWednesday())) {
      newWeek.setWednesday(oldWeek.getWednesday());
    }
    if (name.equals(oldWeek.getThursday())) {
      newWeek.setThursday(oldWeek.getThursday());
    }
    if (name.equals(oldWeek.getFriday())) {
      newWeek.setFriday(oldWeek.getFriday());
    }
    if (name.equals(oldWeek.getSaturday())) {
      newWeek.setSaturday(oldWeek.getSaturday());
    }
    if (name.equals(oldWeek.getSunday())) {
      newWeek.setSunday(oldWeek.getSunday());
    }
    return newWeek;
  }
}