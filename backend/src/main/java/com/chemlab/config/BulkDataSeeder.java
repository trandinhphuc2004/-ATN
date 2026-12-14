package com.chemlab.config;

import com.chemlab.dto.ExamResultDto;
import com.chemlab.entity.*;
import com.chemlab.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Du lieu mau so luong lon de chay thu he thong "co san du lieu" (moi bang chinh ~100-200 ban ghi):
 * <ul>
 *   <li>10 giao vien (gv01..gv10@chemlab.com / teacher123), 2 kiem duyet vien (kd01..kd02 / checker123),
 *       180 hoc sinh (hs001..hs180@chemlab.com / student123)</li>
 *   <li>12 lop 10A1..12A4 (giu lai 10A1, 11A1 cua DataSeeder), moi lop 15 hoc sinh</li>
 *   <li>32 bai hoc theo chuong trinh lop 10-12 (co bai cho duyet / bi tu choi)</li>
 *   <li>~200 cau hoi trac nghiem; dap an cua cau hoi tinh toan (khoi luong mol, so mol, so notron...)
 *       duoc tinh bang code nen luon dung</li>
 *   <li>24 bai kiem tra, ~200 bai nop, ~270 ket qua quiz, tien do bai hoc, phien hoc,
 *       30 bai tap ve nha, thoi khoa bieu cho cac lop moi</li>
 * </ul>
 * Bat bang chemlab.seed.bulk=true (profile docker bat san). Chay sau DataSeeder (khi ung dung da
 * khoi dong xong) va chi chay mot lan: neu da co tai khoan hs001@chemlab.com thi bo qua.
 * Dung Random co seed co dinh nen moi lan tao lai CSDL deu ra cung mot bo du lieu.
 */
@Component
@ConditionalOnProperty(name = "chemlab.seed.bulk", havingValue = "true")
@RequiredArgsConstructor
public class BulkDataSeeder {

  private static final Logger log = LoggerFactory.getLogger(BulkDataSeeder.class);

  private static final String MARKER_EMAIL = "hs001@chemlab.com";
  private static final int STUDENT_COUNT = 180;
  private static final String SCHOOL_YEAR = "2026-2027";

  // ===== Chu de (topic) - phai trung voi topic cua bai hoc de quiz / goi y hoat dong =====
  private static final String T_GEO = "Hình học phân tử";          // co san trong DataSeeder
  private static final String T_BOND = "Liên kết hóa học";         // co san trong DataSeeder
  private static final String T_ATOM = "Cấu tạo nguyên tử";
  private static final String T_PT = "Bảng tuần hoàn";
  private static final String T_REDOX = "Phản ứng oxi hóa – khử";
  private static final String T_ENERGY = "Năng lượng hóa học";
  private static final String T_RATE = "Tốc độ phản ứng";
  private static final String T_HALO = "Nhóm halogen";
  private static final String T_MOL = "Mol và tính toán hóa học";
  private static final String T_EQ = "Cân bằng hóa học";
  private static final String T_NS = "Nitơ và lưu huỳnh";
  private static final String T_ORG = "Đại cương hóa học hữu cơ";
  private static final String T_HC = "Hiđrocacbon";
  private static final String T_ALC = "Ancol – Phenol";
  private static final String T_ACID = "Anđehit – Axit cacboxylic";
  private static final String T_ESTER = "Este – Lipit";
  private static final String T_CARB = "Cacbohiđrat";
  private static final String T_AMIN = "Amin – Amino axit – Protein";
  private static final String T_POLY = "Polime";
  private static final String T_ELEC = "Điện hóa";
  private static final String T_METAL = "Kim loại";

  private static final Map<Integer, List<String>> GRADE_TOPICS = Map.of(
      10, List.of(T_ATOM, T_PT, T_BOND, T_GEO, T_REDOX, T_ENERGY, T_RATE, T_HALO, T_MOL),
      11, List.of(T_EQ, T_NS, T_ORG, T_HC, T_ALC, T_ACID),
      12, List.of(T_ESTER, T_CARB, T_AMIN, T_POLY, T_ELEC, T_METAL));

  private static final String[] CLASS_NAMES =
      {"10A1", "10A2", "10A3", "10A4", "11A1", "11A2", "11A3", "11A4", "12A1", "12A2", "12A3", "12A4"};

  private static final String[] TEACHER_NAMES = {
      "Nguyễn Thị Hồng Nhung", "Trần Văn Hùng", "Lê Thị Thu Hà", "Phạm Quốc Bảo", "Hoàng Minh Tuấn",
      "Vũ Thị Lan Anh", "Đặng Văn Long", "Bùi Thị Mai", "Đỗ Thanh Sơn", "Ngô Thị Phương Thảo"};
  private static final String[] CHECKER_NAMES = {"Phan Văn Khánh", "Dương Thị Ngọc Hân"};

  private static final String[] HO = {"Nguyễn", "Trần", "Lê", "Phạm", "Hoàng", "Huỳnh", "Phan", "Vũ", "Võ",
      "Đặng", "Bùi", "Đỗ", "Hồ", "Ngô", "Dương", "Lý"};
  private static final String[] DEM = {"Văn", "Thị", "Minh", "Hữu", "Đức", "Thanh", "Ngọc", "Quốc", "Gia",
      "Bảo", "Thu", "Hải", "Anh", "Xuân", "Khánh", "Phương"};
  private static final String[] TEN = {"An", "Bình", "Châu", "Dũng", "Giang", "Hà", "Hải", "Hạnh", "Hiếu", "Hoa",
      "Hùng", "Huy", "Khoa", "Lan", "Linh", "Long", "Mai", "Minh", "Nam", "Ngân", "Nhung", "Phong", "Phúc",
      "Quân", "Quỳnh", "Sơn", "Tâm", "Thảo", "Trang", "Trung", "Tú", "Tuấn", "Uyên", "Vy", "Yến", "Đạt"};

  private static final String[][] PERIODS =
      {{"07:00", "07:45"}, {"07:50", "08:35"}, {"08:40", "09:25"}, {"09:35", "10:20"}, {"10:25", "11:10"}};
  private static final String[][] LAB_PERIODS = {{"13:30", "14:15"}, {"14:20", "15:05"}, {"15:15", "16:00"}};

  private final UserRepository userRepository;
  private final ClassRoomRepository classRoomRepository;
  private final LessonRepository lessonRepository;
  private final QuestionRepository questionRepository;
  private final ExamRepository examRepository;
  private final ExamSubmissionRepository examSubmissionRepository;
  private final QuizResultRepository quizResultRepository;
  private final LessonProgressRepository lessonProgressRepository;
  private final StudySessionRepository studySessionRepository;
  private final AssignmentRepository assignmentRepository;
  private final ClassScheduleRepository classScheduleRepository;
  private final MoleculeRepository moleculeRepository;
  private final PasswordEncoder passwordEncoder;
  private final ObjectMapper objectMapper;
  private final JdbcTemplate jdbcTemplate;
  private final PlatformTransactionManager transactionManager;

  private final Random rnd = new Random(20261214L);
  private LocalDateTime now;

  /** Mot lop trong qua trinh tao du lieu. */
  private static final class ClassInfo {
    final int index;
    final int grade;
    final boolean isNew;
    ClassRoom room;
    User mainTeacher;   // giao vien seed dung lop
    User examAuthor;    // nguoi ra de (giao vien demo neu lop co giao vien demo)
    final List<User> students = new ArrayList<>();
    final List<Lesson> lessons = new ArrayList<>();   // bai hoc DA DUYET gan cho lop
    final List<Exam> exams = new ArrayList<>();

    ClassInfo(int index, int grade, boolean isNew) {
      this.index = index;
      this.grade = grade;
      this.isNew = isNew;
    }
  }

  /** Cot thoi gian bi @PrePersist ghi de bang now(): sua lai bang SQL sau khi luu. */
  private record Backdate(String table, String column, Long id, LocalDateTime time) {}

  @EventListener(ApplicationReadyEvent.class)
  public void seed() {
    if (userRepository.existsByEmail(MARKER_EMAIL)) {
      log.info("BulkDataSeeder: du lieu mau da co (tim thay {}), bo qua.", MARKER_EMAIL);
      return;
    }
    long start = System.currentTimeMillis();
    now = LocalDateTime.now().withNano(0);
    List<Backdate> backdates = new ArrayList<>();
    Map<String, Integer> stats = new TransactionTemplate(transactionManager)
        .execute(status -> seedAll(backdates));
    applyBackdates(backdates);
    log.info("BulkDataSeeder: da tao du lieu mau trong {} ms: {}", System.currentTimeMillis() - start, stats);
  }

  // =====================================================================================
  // Tao du lieu
  // =====================================================================================

  private Map<String, Integer> seedAll(List<Backdate> backdates) {
    Map<String, Integer> stats = new LinkedHashMap<>();
    // Ma hoa mat khau mot lan roi dung chung (BCrypt cham, ma hoa 190 lan mat ~15 giay).
    String studentHash = passwordEncoder.encode("student123");
    String teacherHash = passwordEncoder.encode("teacher123");
    String checkerHash = passwordEncoder.encode("checker123");

    // ---------- 1. Giao vien, kiem duyet vien ----------
    List<User> teachers = new ArrayList<>();
    for (int i = 0; i < TEACHER_NAMES.length; i++) {
      User t = userRepository.save(newUser(TEACHER_NAMES[i], String.format("gv%02d@chemlab.com", i + 1),
          teacherHash, User.Role.TEACHER));
      teachers.add(t);
      backdates.add(new Backdate("users", "created_at", t.getId(), daysAgo(150 + rnd.nextInt(60))));
    }
    List<User> checkers = new ArrayList<>();
    for (int i = 0; i < CHECKER_NAMES.length; i++) {
      User c = userRepository.save(newUser(CHECKER_NAMES[i], String.format("kd%02d@chemlab.com", i + 1),
          checkerHash, User.Role.CHECKER));
      checkers.add(c);
      backdates.add(new Backdate("users", "created_at", c.getId(), daysAgo(150 + rnd.nextInt(60))));
    }
    userRepository.findByEmail("checker@chemlab.com").ifPresent(c -> checkers.add(0, c));
    User demoTeacher = userRepository.findByEmail("teacher@chemlab.com").orElse(null);
    User demoTeacher2 = userRepository.findByEmail("teacher2@chemlab.com").orElse(null);
    stats.put("teachers", teachers.size());
    stats.put("checkers", CHECKER_NAMES.length);

    // ---------- 2. Bai hoc ----------
    List<Lesson> existingLessons = lessonRepository.findAll();
    Map<Integer, List<Lesson>> approvedByGrade = new HashMap<>();
    List<User> authors = new ArrayList<>(teachers);
    if (demoTeacher != null) authors.add(demoTeacher);
    int lessonCount = 0;
    for (LessonSpec spec : LESSONS) {
      User author = authors.get(rnd.nextInt(authors.size()));
      User reviewer = checkers.get(rnd.nextInt(checkers.size()));
      Lesson.Status status = switch (spec.status()) {
        case 'P' -> Lesson.Status.PENDING;
        case 'R' -> Lesson.Status.REJECTED;
        default -> Lesson.Status.APPROVED;
      };
      LocalDateTime submitted = status == Lesson.Status.PENDING
          ? randomTimeWithinDays(5) : daysAgo(20 + rnd.nextInt(70));
      Lesson.LessonBuilder b = Lesson.builder()
          .title(spec.title())
          .topic(spec.topic())
          .difficulty(spec.difficulty())
          .content(lessonHtml(spec))
          .status(status)
          .createdBy(author)
          .submittedAt(submitted);
      if (spec.molecule() != null) moleculeRepository.findByFormula(spec.molecule()).ifPresent(b::molecule);
      if (status != Lesson.Status.PENDING) {
        b.reviewedBy(reviewer).reviewedAt(submitted.plusDays(1 + rnd.nextInt(3)).withHour(9 + rnd.nextInt(8)));
      }
      if (status == Lesson.Status.REJECTED) b.reviewNote(REJECT_NOTES.get(spec.title()));
      Lesson saved = lessonRepository.save(b.build());
      lessonCount++;
      if (status == Lesson.Status.APPROVED) {
        approvedByGrade.computeIfAbsent(spec.grade(), g -> new ArrayList<>()).add(saved);
      }
    }
    // Bai hoc co san cua DataSeeder (hinh hoc phan tu, lien ket hoa hoc) thuoc chuong trinh lop 10.
    existingLessons.stream()
        .filter(Lesson::isApproved)
        .filter(l -> T_GEO.equals(l.getTopic()) || T_BOND.equals(l.getTopic()))
        .forEach(l -> approvedByGrade.computeIfAbsent(10, g -> new ArrayList<>()).add(0, l));
    stats.put("lessons", lessonCount);

    // ---------- 3. Lop hoc ----------
    Map<String, ClassRoom> existingClasses = classRoomRepository.findAll().stream()
        .collect(Collectors.toMap(c -> c.getName().toUpperCase(), c -> c, (a, b) -> a));
    List<ClassInfo> classes = new ArrayList<>();
    int newClassCount = 0;
    for (int i = 0; i < CLASS_NAMES.length; i++) {
      String name = CLASS_NAMES[i];
      int grade = Integer.parseInt(name.substring(0, 2));
      ClassRoom room = existingClasses.get(name);
      ClassInfo info = new ClassInfo(i, grade, room == null);
      if (room == null) {
        room = ClassRoom.builder()
            .name(name)
            .gradeLevel(grade)
            .schoolYear(SCHOOL_YEAR)
            .description("Lớp " + name + " – khối " + grade + ", năm học " + SCHOOL_YEAR)
            .build();
        newClassCount++;
      } else {
        // Bai hoc da gan san cho lop cu (vd. 11A1 co bai lien ket hoa hoc)
        room.getLessons().stream().filter(Lesson::isApproved).forEach(info.lessons::add);
      }
      info.mainTeacher = teachers.get(i % teachers.size());
      room.getTeachers().add(info.mainTeacher);
      info.examAuthor = info.mainTeacher;
      // Giao vien demo day them 1 lop moi -> dang nhap tai khoan demo cung thay nhieu du lieu
      if (demoTeacher != null && (name.equals("10A1") || name.equals("10A2"))) {
        room.getTeachers().add(demoTeacher);
        info.examAuthor = demoTeacher;
      }
      if (demoTeacher2 != null && (name.equals("11A1") || name.equals("11A2"))) {
        room.getTeachers().add(demoTeacher2);
        info.examAuthor = demoTeacher2;
      }
      for (Lesson l : approvedByGrade.getOrDefault(grade, List.of())) {
        room.getLessons().add(l);
        if (!info.lessons.contains(l)) info.lessons.add(l);
      }
      info.room = classRoomRepository.save(room);
      if (info.isNew) {
        backdates.add(new Backdate("classrooms", "created_at", info.room.getId(), daysAgo(120 + rnd.nextInt(10))));
      }
      classes.add(info);
    }
    stats.put("newClasses", newClassCount);

    // ---------- 4. Hoc sinh ----------
    Map<User, Double> ability = new HashMap<>();
    for (int i = 0; i < STUDENT_COUNT; i++) {
      ClassInfo ci = classes.get(i % classes.size());
      User s = newUser(randomStudentName(), String.format("hs%03d@chemlab.com", i + 1), studentHash,
          User.Role.STUDENT);
      s.setClassRoom(ci.room);
      s = userRepository.save(s);
      ci.students.add(s);
      // "Hoc luc" cua hoc sinh: xac suat tra loi dung mot cau o muc trung binh
      ability.put(s, clamp(0.64 + rnd.nextGaussian() * 0.16, 0.25, 0.97));
      backdates.add(new Backdate("users", "created_at", s.getId(), daysAgo(90 + rnd.nextInt(60))));
    }
    stats.put("students", STUDENT_COUNT);

    // ---------- 5. Ngan hang cau hoi ----------
    List<Question> newQuestions = questionRepository.saveAll(buildQuestions());
    stats.put("questions", newQuestions.size());
    Map<String, List<Question>> questionsByTopic = questionRepository.findAll().stream()
        .filter(q -> q.getTopic() != null)
        .collect(Collectors.groupingBy(Question::getTopic));

    // ---------- 6. Bai kiem tra + bai nop ----------
    int examCount = 0;
    int submissionCount = 0;
    for (ClassInfo ci : classes) {
      List<String> topics = GRADE_TOPICS.get(ci.grade);
      // De 15 phut: lay cac chu de lien tiep (bat dau tu chu de theo chi so lop) den khi du 10 cau
      List<String> focus = new ArrayList<>();
      List<Question> focusPool = new ArrayList<>();
      for (int k = 0; k < topics.size() && focusPool.size() < 10; k++) {
        String topic = topics.get((ci.index + k) % topics.size());
        List<Question> qs = questionsByTopic.getOrDefault(topic, List.of());
        if (qs.isEmpty()) continue;
        focus.add(topic);
        focusPool.addAll(qs);
      }
      List<Question> gradePool = topics.stream()
          .flatMap(t -> questionsByTopic.getOrDefault(t, List.of()).stream())
          .collect(Collectors.toList());

      Exam quick = examRepository.save(Exam.builder()
          .title("Kiểm tra 15 phút: " + String.join(", ", focus))
          .description("Bài kiểm tra nhanh lớp " + ci.room.getName() + ", 10 câu trắc nghiệm.")
          .createdBy(ci.examAuthor)
          .timeLimitMinutes(15)
          .randomOrder(true)
          .topic(focus.isEmpty() ? null : focus.get(0))
          .difficulty("EASY")
          .active(true)
          .questions(sample(focusPool, 10))
          .build());
      Exam midterm = examRepository.save(Exam.builder()
          .title("Kiểm tra giữa kì I – Lớp " + ci.room.getName())
          .description("Đề tổng hợp các chủ đề đã học của khối " + ci.grade + ", làm trong 45 phút.")
          .createdBy(ci.examAuthor)
          .timeLimitMinutes(45)
          .randomOrder(false)
          .topic("Tổng hợp khối " + ci.grade)
          .difficulty("MEDIUM")
          .active(true)
          .questions(sample(gradePool, 20))
          .build());
      for (Exam e : List.of(quick, midterm)) {
        ci.room.getExams().add(e);
        ci.exams.add(e);
        backdates.add(new Backdate("exams", "created_at", e.getId(), daysAgo(32 + rnd.nextInt(14))));
        examCount++;
        for (User s : ci.students) {
          if (rnd.nextDouble() < 0.7) {
            examSubmissionRepository.save(buildSubmission(e, s, ability.get(s)));
            submissionCount++;
          }
        }
      }
    }
    stats.put("exams", examCount);
    stats.put("examSubmissions", submissionCount);

    // ---------- 7. Ket qua quiz + XP / cap do / huy hieu ----------
    int quizCount = 0;
    for (ClassInfo ci : classes) {
      List<String> topics = GRADE_TOPICS.get(ci.grade);
      for (User s : ci.students) {
        int xp = 0;
        boolean perfect = false;
        int n = rnd.nextInt(4);
        for (int k = 0; k < n; k++) {
          int total = rnd.nextBoolean() ? 5 : 10;
          int score = 0;
          for (int q = 0; q < total; q++) if (rnd.nextDouble() < ability.get(s)) score++;
          QuizResult r = quizResultRepository.save(QuizResult.builder()
              .user(s)
              .score(score)
              .totalQuestions(total)
              .topic(topics.get(rnd.nextInt(topics.size())))
              .build());
          backdates.add(new Backdate("quiz_results", "completed_at", r.getId(), randomTimeWithinDays(30)));
          double pct = score * 100.0 / total;
          xp += 50 + (int) (pct / 2);   // giong QuizService.submitQuiz
          perfect |= score == total;
          quizCount++;
        }
        s.setXp(xp);
        s.setLevel(levelForXp(xp));
        List<String> badges = new ArrayList<>();
        if (perfect) badges.add("Quiz Whiz");
        s.setBadges(badges);
      }
    }
    stats.put("quizResults", quizCount);

    // ---------- 8. Tien do bai hoc + phien hoc ----------
    int progressCount = 0;
    int sessionCount = 0;
    for (ClassInfo ci : classes) {
      if (ci.lessons.isEmpty()) continue;
      for (User s : ci.students) {
        List<Lesson> shuffled = new ArrayList<>(ci.lessons);
        Collections.shuffle(shuffled, rnd);
        int done = 1 + rnd.nextInt(Math.min(4, shuffled.size()));
        for (int k = 0; k < done; k++) {
          lessonProgressRepository.save(LessonProgress.builder()
              .user(s)
              .lesson(shuffled.get(k))
              .completed(true)
              .completedAt(randomTimeWithinDays(30))
              .build());
          progressCount++;
        }
        int sessions = rnd.nextInt(4);
        for (int k = 0; k < sessions; k++) {
          // Mot nua phien hoc nam trong 7 ngay gan nhat de bieu do "tuan nay" co du lieu
          LocalDateTime started = rnd.nextBoolean() ? randomTimeWithinDays(6) : randomTimeWithinDays(30);
          int minutes = 5 + rnd.nextInt(41);
          studySessionRepository.save(StudySession.builder()
              .user(s)
              .activityType("LESSON")
              .referenceId(shuffled.get(rnd.nextInt(shuffled.size())).getId())
              .durationMinutes(minutes)
              .startedAt(started)
              .endedAt(started.plusMinutes(minutes))
              .build());
          sessionCount++;
        }
      }
    }
    stats.put("lessonProgress", progressCount);
    stats.put("studySessions", sessionCount);

    // ---------- 9. Bai tap ve nha ----------
    Map<User, Integer> teacherGrade = new LinkedHashMap<>();
    for (ClassInfo ci : classes) {
      teacherGrade.putIfAbsent(ci.mainTeacher, ci.grade);
      if (ci.examAuthor != ci.mainTeacher) teacherGrade.putIfAbsent(ci.examAuthor, ci.grade);
    }
    List<User> assignmentAuthors = new ArrayList<>(teacherGrade.keySet());
    int assignmentCount = 0;
    for (int i = 0; i < 30; i++) {
      User author = assignmentAuthors.get(i % assignmentAuthors.size());
      List<String> topics = GRADE_TOPICS.get(teacherGrade.get(author));
      String topic = topics.get(rnd.nextInt(topics.size()));
      String[] tpl = ASSIGNMENT_TEMPLATES[rnd.nextInt(ASSIGNMENT_TEMPLATES.length)];
      LocalDateTime created = randomTimeWithinDays(30);
      Assignment a = assignmentRepository.save(Assignment.builder()
          .title(tpl[0] + ": " + topic)
          .description(tpl[1].replace("{n}", String.valueOf(1 + rnd.nextInt(5))))
          .teacher(author)
          .dueDate(created.plusDays(7 + rnd.nextInt(15)).withHour(23).withMinute(59))
          .build());
      backdates.add(new Backdate("assignments", "created_at", a.getId(), created));
      assignmentCount++;
    }
    stats.put("assignments", assignmentCount);

    // ---------- 10. Thoi khoa bieu cho cac lop moi ----------
    Set<String> busy = new HashSet<>();
    int slotCount = 0;
    for (ClassInfo ci : classes) {
      if (!ci.isNew) continue;  // 10A1, 11A1 da co thoi khoa bieu tu DataSeeder
      String room = "P." + (ci.grade - 9) + String.format("%02d", ci.index % 4 + 1);
      for (int k = 0; k < 3; k++) {
        boolean lab = k == 2;
        String[][] periods = lab ? LAB_PERIODS : PERIODS;
        Lesson lesson = ci.lessons.isEmpty() ? null : ci.lessons.get((ci.index + k) % ci.lessons.size());
        outer:
        for (int d = 0; d < 6; d++) {
          DayOfWeek day = DayOfWeek.of(1 + (ci.index + 2 * k + d) % 6);
          for (int p = 0; p < periods.length; p++) {
            String[] per = periods[(ci.index + k + p) % periods.length];
            String classKey = "C" + ci.room.getId() + day + per[0];
            String teacherKey = "T" + ci.mainTeacher.getId() + day + per[0];
            if (busy.contains(classKey) || busy.contains(teacherKey)) continue;
            busy.add(classKey);
            busy.add(teacherKey);
            classScheduleRepository.save(ClassSchedule.builder()
                .classRoom(ci.room)
                .dayOfWeek(day)
                .startTime(LocalTime.parse(per[0]))
                .endTime(LocalTime.parse(per[1]))
                .title(lab ? "Hóa học – Thực hành" : "Hóa học – Tiết " + (k + 1))
                .lesson(lesson)
                .teacher(ci.mainTeacher)
                .room(lab ? "Phòng thí nghiệm " + (ci.index % 2 + 1) : room)
                .note(lab ? "Mang áo blouse và kính bảo hộ" : null)
                .build());
            slotCount++;
            break outer;
          }
        }
      }
    }
    stats.put("scheduleSlots", slotCount);
    return stats;
  }

  private User newUser(String name, String email, String hash, User.Role role) {
    return User.builder()
        .name(name)
        .email(email)
        .passwordHash(hash)
        .role(role)
        .xp(0)
        .level(1)
        .badges(new ArrayList<>())
        .build();
  }

  private ExamSubmission buildSubmission(Exam exam, User student, double ability) {
    List<ExamResultDto.ExamQuestionResult> details = new ArrayList<>();
    int score = 0;
    for (Question q : exam.getQuestions()) {
      double p = ability + ("EASY".equals(q.getDifficulty()) ? 0.12 : "HARD".equals(q.getDifficulty()) ? -0.15 : 0);
      boolean correct = rnd.nextDouble() < clamp(p, 0.05, 0.99);
      String selected = q.getCorrectAnswer();
      if (!correct) {
        List<String> wrong = new ArrayList<>(List.of("A", "B", "C", "D"));
        wrong.remove(q.getCorrectAnswer());
        selected = wrong.get(rnd.nextInt(wrong.size()));
      } else {
        score++;
      }
      details.add(ExamResultDto.ExamQuestionResult.builder()
          .questionId(q.getId())
          .question(q.getQuestion())
          .selectedAnswer(selected)
          .correctAnswer(q.getCorrectAnswer())
          .correct(correct)
          .optionA(q.getOptionA())
          .optionB(q.getOptionB())
          .optionC(q.getOptionC())
          .optionD(q.getOptionD())
          .explanation(q.getExplanation())
          .build());
    }
    String json;
    try {
      json = objectMapper.writeValueAsString(details);
    } catch (Exception e) {
      json = "[]";
    }
    LocalDateTime submitted = randomTimeWithinDays(29);
    int minutes = Math.max(2, exam.getTimeLimitMinutes() / 3 + rnd.nextInt(Math.max(1, exam.getTimeLimitMinutes() * 2 / 3)));
    return ExamSubmission.builder()
        .exam(exam)
        .student(student)
        .score(score)
        .totalQuestions(exam.getQuestions().size())
        .answersData(json)
        .startedAt(submitted.minusMinutes(minutes))
        .submittedAt(submitted)
        .build();
  }

  private void applyBackdates(List<Backdate> backdates) {
    try {
      Map<String, List<Object[]>> bySql = new LinkedHashMap<>();
      for (Backdate b : backdates) {
        // Ten bang / cot la hang so trong code nay, khong lay tu du lieu nguoi dung.
        String sql = "UPDATE " + b.table() + " SET " + b.column() + " = ? WHERE id = ?";
        bySql.computeIfAbsent(sql, k -> new ArrayList<>()).add(new Object[]{Timestamp.valueOf(b.time()), b.id()});
      }
      bySql.forEach(jdbcTemplate::batchUpdate);
    } catch (Exception e) {
      log.warn("BulkDataSeeder: khong cap nhat duoc ngay tao cua du lieu mau: {}", e.getMessage());
    }
  }

  // =====================================================================================
  // Tien ich
  // =====================================================================================

  private LocalDateTime daysAgo(int days) {
    return now.minusDays(days).withHour(7 + rnd.nextInt(12)).withMinute(rnd.nextInt(60)).withSecond(0);
  }

  /** Thoi diem ngau nhien trong khoang [now - maxDaysAgo ngay, now], gio hoc 7h-21h. */
  private LocalDateTime randomTimeWithinDays(int maxDaysAgo) {
    LocalDateTime t = now.minusDays(rnd.nextInt(maxDaysAgo + 1))
        .withHour(7 + rnd.nextInt(14)).withMinute(rnd.nextInt(60)).withSecond(0);
    return t.isAfter(now) ? now.minusMinutes(5 + rnd.nextInt(120)) : t;
  }

  private String randomStudentName() {
    return HO[rnd.nextInt(HO.length)] + " " + DEM[rnd.nextInt(DEM.length)] + " " + TEN[rnd.nextInt(TEN.length)];
  }

  private <T> List<T> sample(List<T> pool, int n) {
    List<T> copy = new ArrayList<>(new LinkedHashSet<>(pool));
    Collections.shuffle(copy, rnd);
    return new ArrayList<>(copy.subList(0, Math.min(n, copy.size())));
  }

  private static double clamp(double v, double lo, double hi) {
    return Math.max(lo, Math.min(hi, v));
  }

  /** Cung cong thuc voi GamificationService: len cap 2 can 100 XP, moi cap sau can gap 1,25 lan. */
  private static int levelForXp(int xp) {
    int level = 1;
    while (xp >= xpForLevel(level + 1)) level++;
    return level;
  }

  private static int xpForLevel(int level) {
    int total = 0;
    for (int i = 2; i <= level; i++) total += (int) (100 * Math.pow(1.25, i - 2));
    return total;
  }

  private static String lessonHtml(LessonSpec s) {
    StringBuilder sb = new StringBuilder();
    sb.append("<h2>").append(s.title()).append("</h2>\n");
    sb.append("<p>").append(s.intro()).append("</p>\n");
    sb.append("<h3>1. Kiến thức trọng tâm</h3>\n<ul>\n");
    for (String p : s.points()) sb.append("  <li>").append(p).append("</li>\n");
    sb.append("</ul>\n");
    sb.append("<h3>2. Ghi nhớ</h3>\n<p>").append(s.remember()).append("</p>\n");
    return sb.toString();
  }

  // =====================================================================================
  // Ngan hang cau hoi
  // =====================================================================================

  private List<Question> buildQuestions() {
    List<Question> list = new ArrayList<>();

    // --- Nguyen to: so hieu nguyen tu, chu ki, so notron ---
    for (Element e : ELEMENTS) {
      list.add(mcq("Số hiệu nguyên tử (Z) của nguyên tố " + e.name() + " (" + e.sym() + ") là bao nhiêu?",
          String.valueOf(e.z()),
          intCandidates(e.z(), List.of(e.z() - 2, e.z() - 1, e.z() + 1, e.z() + 2, e.z() + 3)),
          T_ATOM, "EASY",
          "Nguyên tố " + e.name() + " nằm ở ô số " + e.z() + " trong bảng tuần hoàn nên Z = " + e.z()
              + ": hạt nhân có " + e.z() + " proton, nguyên tử trung hòa có " + e.z() + " electron."));

      List<String> periods = new ArrayList<>();
      for (int p : List.of(e.period() - 1, e.period() + 1, e.period() - 2, e.period() + 2, e.period() + 3)) {
        if (p >= 1 && p <= 7) periods.add("Chu kì " + p);
      }
      list.add(mcq("Nguyên tố " + e.name() + " (" + e.sym() + ", Z = " + e.z()
              + ") thuộc chu kì nào trong bảng tuần hoàn?",
          "Chu kì " + e.period(), periods, T_PT, "MEDIUM",
          "Nguyên tử " + e.sym() + " có " + e.period() + " lớp electron nên " + e.name()
              + " thuộc chu kì " + e.period() + "."));

      if (!e.sym().equals("H")) {
        int n = e.a() - e.z();
        list.add(mcq("Một nguyên tử " + e.name() + " (" + e.sym() + ") có số khối A = " + e.a()
                + ". Số nơtron trong hạt nhân nguyên tử này là bao nhiêu?",
            String.valueOf(n),
            intCandidates(n, List.of(e.z(), e.a(), n - 1, n + 1, n + 2)),
            T_ATOM, "MEDIUM",
            "Z(" + e.sym() + ") = " + e.z() + " nên N = A − Z = " + e.a() + " − " + e.z() + " = " + n + "."));
      }
    }

    // --- Hop chat: ten goi, khoi luong mol, so mol ---
    BigDecimal[] nValues = {new BigDecimal("0.1"), new BigDecimal("0.2"), new BigDecimal("0.25"),
        new BigDecimal("0.5"), new BigDecimal("1.5"), new BigDecimal("2")};
    for (int i = 0; i < COMPOUNDS.size(); i++) {
      Compound c = COMPOUNDS.get(i);
      String disp = sub(c.formula());
      List<String> sameKind = COMPOUNDS.stream()
          .filter(o -> o.organic() == c.organic() && !o.name().equals(c.name()))
          .map(Compound::name).collect(Collectors.toList());
      list.add(mcq("Hợp chất có công thức " + disp + " có tên gọi là gì?", c.name(), sameKind,
          c.topic(), "EASY", disp + " có tên gọi là " + c.name() + "."));

      Map<String, Integer> atoms = parseFormula(c.formula());
      BigDecimal molar = molarMass(atoms);
      List<String> molarOptions = new ArrayList<>();
      for (int delta : new int[]{-16, -2, 2, 16, -1, 1, 18}) {
        BigDecimal v = molar.add(BigDecimal.valueOf(delta));
        if (v.signum() > 0) molarOptions.add(num(v) + " g/mol");
      }
      int atomTotal = atoms.values().stream().mapToInt(Integer::intValue).sum();
      list.add(mcq("Khối lượng mol phân tử của " + c.name() + " (" + disp + ") là bao nhiêu?",
          num(molar) + " g/mol", molarOptions, T_MOL, atomTotal > 6 ? "MEDIUM" : "EASY",
          "M(" + disp + ") = " + molarBreakdown(atoms) + " = " + num(molar) + " g/mol."));

      if (i % 2 == 0) {
        BigDecimal n = nValues[rnd.nextInt(nValues.length)];
        BigDecimal m = n.multiply(molar);
        List<String> nOptions = List.of(
            num(n.multiply(BigDecimal.valueOf(2))) + " mol",
            num(n.divide(BigDecimal.valueOf(2), 4, RoundingMode.HALF_UP)) + " mol",
            num(n.multiply(BigDecimal.TEN)) + " mol",
            num(n.divide(BigDecimal.TEN, 4, RoundingMode.HALF_UP)) + " mol");
        list.add(mcq("Số mol có trong " + num(m) + " gam " + disp + " là bao nhiêu?",
            num(n) + " mol", nOptions, T_MOL, c.organic() ? "HARD" : "MEDIUM",
            "M(" + disp + ") = " + num(molar) + " g/mol nên n = m / M = " + num(m) + " / " + num(molar)
                + " = " + num(n) + " mol."));
      }
    }

    // --- So oxi hoa ---
    for (OxState o : OX_STATES) {
      List<String> options = new ArrayList<>();
      for (int d : new int[]{1, -1, 2, -2, 3, -3}) {
        int v = o.value() + d;
        if (v >= -4 && v <= 7) options.add(signed(v));
      }
      list.add(mcq("Số oxi hóa của " + o.element() + " trong " + sub(o.formula()) + " là bao nhiêu?",
          signed(o.value()), options, T_REDOX, Math.abs(o.value()) >= 5 ? "MEDIUM" : "EASY",
          o.explanation()));
    }

    // --- Cau hoi ly thuyet viet tay ---
    for (ConceptQ q : CONCEPT_QUESTIONS) {
      list.add(mcq(q.question(), q.correct(), List.of(q.d1(), q.d2(), q.d3()), q.topic(), q.difficulty(),
          q.explanation()));
    }
    return list;
  }

  /** Tao cau hoi 4 lua chon, xao vi tri dap an dung. */
  private Question mcq(String text, String correct, List<String> distractors, String topic, String difficulty,
      String explanation) {
    List<String> pool = new ArrayList<>(new LinkedHashSet<>(distractors));
    pool.remove(correct);
    Collections.shuffle(pool, rnd);
    List<String> options = new ArrayList<>();
    options.add(correct);
    options.addAll(pool.subList(0, Math.min(3, pool.size())));
    if (options.size() < 4) throw new IllegalStateException("Khong du phuong an nhieu cho cau: " + text);
    Collections.shuffle(options, rnd);
    return Question.builder()
        .question(text)
        .optionA(options.get(0))
        .optionB(options.get(1))
        .optionC(options.get(2))
        .optionD(options.get(3))
        .correctAnswer(String.valueOf((char) ('A' + options.indexOf(correct))))
        .topic(topic)
        .difficulty(difficulty)
        .explanation(explanation)
        .build();
  }

  private static List<String> intCandidates(int correct, List<Integer> candidates) {
    return candidates.stream().filter(v -> v > 0 && v != correct).distinct().map(String::valueOf)
        .collect(Collectors.toList());
  }

  private static String signed(int v) {
    return v > 0 ? "+" + v : v < 0 ? "−" + (-v) : "0";
  }

  /** So kieu Viet Nam: bo so 0 thua, dau phay thap phan. */
  private static String num(BigDecimal v) {
    return v.stripTrailingZeros().toPlainString().replace('.', ',');
  }

  /** H2SO4 -> H₂SO₄ */
  private static String sub(String formula) {
    StringBuilder sb = new StringBuilder();
    for (char ch : formula.toCharArray()) {
      sb.append(Character.isDigit(ch) ? (char) ('₀' + (ch - '0')) : ch);
    }
    return sb.toString();
  }

  /** Phan tich cong thuc (ho tro ngoac): Ca(OH)2 -> {Ca=1, O=2, H=2}. Huu co: C, H dung truoc. */
  static Map<String, Integer> parseFormula(String formula) {
    Map<String, Integer> raw = parseGroup(formula, new int[]{0});
    if (raw.containsKey("C") && raw.containsKey("H")) {
      Map<String, Integer> ordered = new LinkedHashMap<>();
      ordered.put("C", raw.get("C"));
      ordered.put("H", raw.get("H"));
      raw.forEach(ordered::putIfAbsent);
      return ordered;
    }
    return raw;
  }

  private static Map<String, Integer> parseGroup(String f, int[] pos) {
    Map<String, Integer> res = new LinkedHashMap<>();
    while (pos[0] < f.length()) {
      char c = f.charAt(pos[0]);
      if (c == '(') {
        pos[0]++;
        Map<String, Integer> inner = parseGroup(f, pos);
        pos[0]++; // bo qua ')'
        int mult = readNumber(f, pos);
        inner.forEach((k, v) -> res.merge(k, v * mult, Integer::sum));
      } else if (c == ')') {
        return res;
      } else if (Character.isUpperCase(c)) {
        int s = pos[0]++;
        while (pos[0] < f.length() && Character.isLowerCase(f.charAt(pos[0]))) pos[0]++;
        String el = f.substring(s, pos[0]);
        res.merge(el, readNumber(f, pos), Integer::sum);
      } else {
        throw new IllegalArgumentException("Cong thuc khong hop le: " + f);
      }
    }
    return res;
  }

  private static int readNumber(String f, int[] pos) {
    int s = pos[0];
    while (pos[0] < f.length() && Character.isDigit(f.charAt(pos[0]))) pos[0]++;
    return s == pos[0] ? 1 : Integer.parseInt(f.substring(s, pos[0]));
  }

  private static BigDecimal molarMass(Map<String, Integer> atoms) {
    BigDecimal m = BigDecimal.ZERO;
    for (Map.Entry<String, Integer> e : atoms.entrySet()) {
      m = m.add(atomicMass(e.getKey()).multiply(BigDecimal.valueOf(e.getValue())));
    }
    return m;
  }

  private static String molarBreakdown(Map<String, Integer> atoms) {
    return atoms.entrySet().stream()
        .map(e -> (e.getValue() == 1 ? "" : e.getValue() + "×") + num(atomicMass(e.getKey())))
        .collect(Collectors.joining(" + "));
  }

  private static BigDecimal atomicMass(String el) {
    String m = ATOMIC_MASS.get(el);
    if (m == null) throw new IllegalArgumentException("Chua co nguyen tu khoi cua " + el);
    return new BigDecimal(m);
  }

  // =====================================================================================
  // Du lieu tinh
  // =====================================================================================

  /** Nguyen tu khoi lam tron theo SGK. */
  private static final Map<String, String> ATOMIC_MASS = Map.ofEntries(
      Map.entry("H", "1"), Map.entry("He", "4"), Map.entry("Li", "7"), Map.entry("C", "12"),
      Map.entry("N", "14"), Map.entry("O", "16"), Map.entry("F", "19"), Map.entry("Na", "23"),
      Map.entry("Mg", "24"), Map.entry("Al", "27"), Map.entry("Si", "28"), Map.entry("P", "31"),
      Map.entry("S", "32"), Map.entry("Cl", "35.5"), Map.entry("K", "39"), Map.entry("Ca", "40"),
      Map.entry("Mn", "55"), Map.entry("Fe", "56"), Map.entry("Cu", "64"), Map.entry("Zn", "65"),
      Map.entry("Br", "80"), Map.entry("Ag", "108"), Map.entry("I", "127"), Map.entry("Ba", "137"));

  private record Element(String sym, String name, int z, int a, int period) {}

  /** a = so khoi cua mot dong vi ben, pho bien cua nguyen to. */
  private static final List<Element> ELEMENTS = List.of(
      new Element("H", "hiđro", 1, 1, 1), new Element("He", "heli", 2, 4, 1),
      new Element("Li", "liti", 3, 7, 2), new Element("C", "cacbon", 6, 12, 2),
      new Element("N", "nitơ", 7, 14, 2), new Element("O", "oxi", 8, 16, 2),
      new Element("F", "flo", 9, 19, 2), new Element("Ne", "neon", 10, 20, 2),
      new Element("Na", "natri", 11, 23, 3), new Element("Mg", "magie", 12, 24, 3),
      new Element("Al", "nhôm", 13, 27, 3), new Element("Si", "silic", 14, 28, 3),
      new Element("P", "photpho", 15, 31, 3), new Element("S", "lưu huỳnh", 16, 32, 3),
      new Element("Cl", "clo", 17, 35, 3), new Element("K", "kali", 19, 39, 4),
      new Element("Ca", "canxi", 20, 40, 4), new Element("Fe", "sắt", 26, 56, 4),
      new Element("Cu", "đồng", 29, 63, 4), new Element("Zn", "kẽm", 30, 64, 4),
      new Element("Br", "brom", 35, 79, 4), new Element("Ag", "bạc", 47, 107, 5),
      new Element("I", "iot", 53, 127, 5), new Element("Ba", "bari", 56, 138, 6));

  private record Compound(String formula, String name, String topic, boolean organic) {}

  private static final List<Compound> COMPOUNDS = List.of(
      new Compound("H2O", "Nước", T_BOND, false),
      new Compound("CO2", "Cacbon đioxit", T_BOND, false),
      new Compound("NH3", "Amoniac", T_NS, false),
      new Compound("HCl", "Hiđro clorua", T_HALO, false),
      new Compound("H2SO4", "Axit sunfuric", T_NS, false),
      new Compound("HNO3", "Axit nitric", T_NS, false),
      new Compound("H3PO4", "Axit photphoric", T_NS, false),
      new Compound("SO2", "Lưu huỳnh đioxit", T_NS, false),
      new Compound("NaOH", "Natri hiđroxit", T_METAL, false),
      new Compound("NaCl", "Natri clorua", T_HALO, false),
      new Compound("BaCl2", "Bari clorua", T_HALO, false),
      new Compound("KMnO4", "Kali pemanganat", T_REDOX, false),
      new Compound("CaCO3", "Canxi cacbonat", T_METAL, false),
      new Compound("Ca(OH)2", "Canxi hiđroxit", T_METAL, false),
      new Compound("CuSO4", "Đồng(II) sunfat", T_METAL, false),
      new Compound("Fe2O3", "Sắt(III) oxit", T_METAL, false),
      new Compound("Fe3O4", "Oxit sắt từ", T_METAL, false),
      new Compound("Al2O3", "Nhôm oxit", T_METAL, false),
      new Compound("Al2(SO4)3", "Nhôm sunfat", T_METAL, false),
      new Compound("Na2CO3", "Natri cacbonat", T_METAL, false),
      new Compound("AgNO3", "Bạc nitrat", T_METAL, false),
      new Compound("MgO", "Magie oxit", T_METAL, false),
      new Compound("CH4", "Metan", T_HC, true),
      new Compound("C2H4", "Etilen", T_HC, true),
      new Compound("C2H2", "Axetilen", T_HC, true),
      new Compound("C6H6", "Benzen", T_HC, true),
      new Compound("C2H5OH", "Ancol etylic", T_ALC, true),
      new Compound("C6H5OH", "Phenol", T_ALC, true),
      new Compound("C3H5(OH)3", "Glixerol", T_ALC, true),
      new Compound("CH3COOH", "Axit axetic", T_ACID, true),
      new Compound("CH3COOC2H5", "Etyl axetat", T_ESTER, true),
      new Compound("C6H12O6", "Glucozơ", T_CARB, true),
      new Compound("C12H22O11", "Saccarozơ", T_CARB, true),
      new Compound("CH3NH2", "Metylamin", T_AMIN, true),
      new Compound("H2NCH2COOH", "Glyxin", T_AMIN, true));

  private record OxState(String formula, String element, int value, String explanation) {}

  private static final List<OxState> OX_STATES = List.of(
      new OxState("H2SO4", "S", 6, "Gọi số oxi hóa của S là x: 2(+1) + x + 4(−2) = 0 ⇒ x = +6."),
      new OxState("HNO3", "N", 5, "Gọi số oxi hóa của N là x: (+1) + x + 3(−2) = 0 ⇒ x = +5."),
      new OxState("NH3", "N", -3, "Gọi số oxi hóa của N là x: x + 3(+1) = 0 ⇒ x = −3."),
      new OxState("KMnO4", "Mn", 7, "Gọi số oxi hóa của Mn là x: (+1) + x + 4(−2) = 0 ⇒ x = +7."),
      new OxState("Fe2O3", "Fe", 3, "Gọi số oxi hóa của Fe là x: 2x + 3(−2) = 0 ⇒ x = +3."),
      new OxState("SO2", "S", 4, "Gọi số oxi hóa của S là x: x + 2(−2) = 0 ⇒ x = +4."),
      new OxState("H2S", "S", -2, "Gọi số oxi hóa của S là x: 2(+1) + x = 0 ⇒ x = −2."),
      new OxState("CO2", "C", 4, "Gọi số oxi hóa của C là x: x + 2(−2) = 0 ⇒ x = +4."),
      new OxState("CH4", "C", -4, "Gọi số oxi hóa của C là x: x + 4(+1) = 0 ⇒ x = −4."),
      new OxState("K2Cr2O7", "Cr", 6, "Gọi số oxi hóa của Cr là x: 2(+1) + 2x + 7(−2) = 0 ⇒ x = +6."),
      new OxState("NO2", "N", 4, "Gọi số oxi hóa của N là x: x + 2(−2) = 0 ⇒ x = +4."),
      new OxState("H2O2", "O", -1, "Trong H₂O₂, H có số oxi hóa +1: 2(+1) + 2x = 0 ⇒ x = −1 (trường hợp đặc biệt của oxi)."),
      new OxState("KClO3", "Cl", 5, "Gọi số oxi hóa của Cl là x: (+1) + x + 3(−2) = 0 ⇒ x = +5."),
      new OxState("Cl2", "Cl", 0, "Cl₂ là đơn chất nên số oxi hóa của Cl bằng 0."));

  private record ConceptQ(String topic, String difficulty, String question, String correct, String d1, String d2,
      String d3, String explanation) {}

  private static final List<ConceptQ> CONCEPT_QUESTIONS = List.of(
      new ConceptQ(T_EQ, "EASY", "Dung dịch có [H⁺] = 10⁻³ M thì có pH bằng bao nhiêu?",
          "3", "11", "7", "−3", "pH = −lg[H⁺] = −lg(10⁻³) = 3."),
      new ConceptQ(T_EQ, "MEDIUM",
          "Cho cân bằng N₂(k) + 3H₂(k) ⇌ 2NH₃(k), ΔH < 0. Tác động nào làm cân bằng chuyển dịch theo chiều thuận?",
          "Tăng áp suất của hệ", "Tăng nhiệt độ", "Giảm áp suất của hệ", "Thêm chất xúc tác",
          "Tăng áp suất, cân bằng chuyển dịch theo chiều giảm số mol khí (4 mol → 2 mol), tức chiều thuận. Chất xúc tác không làm chuyển dịch cân bằng."),
      new ConceptQ(T_EQ, "EASY", "Dung dịch nào sau đây có pH > 7?",
          "NaOH", "NaCl", "HCl", "H₂SO₄", "NaOH là bazơ mạnh nên dung dịch có môi trường kiềm, pH > 7."),
      new ConceptQ(T_ENERGY, "EASY", "Phản ứng tỏa nhiệt có biến thiên enthalpy như thế nào?",
          "ΔH < 0", "ΔH > 0", "ΔH = 0", "Không xác định được",
          "Phản ứng tỏa nhiệt giải phóng năng lượng ra môi trường nên ΔH < 0."),
      new ConceptQ(T_ENERGY, "MEDIUM", "Quá trình nào sau đây là quá trình thu nhiệt?",
          "Nung đá vôi: CaCO₃ → CaO + CO₂", "Đốt cháy than", "Phản ứng trung hòa axit – bazơ", "Đốt cháy khí metan",
          "Phản ứng nhiệt phân CaCO₃ cần cung cấp nhiệt liên tục nên là phản ứng thu nhiệt."),
      new ConceptQ(T_RATE, "EASY", "Yếu tố nào sau đây KHÔNG làm tăng tốc độ phản ứng giữa kẽm và dung dịch HCl?",
          "Pha loãng dung dịch HCl", "Tăng nhiệt độ", "Dùng kẽm bột thay cho kẽm viên", "Tăng nồng độ HCl",
          "Pha loãng làm giảm nồng độ HCl nên tốc độ phản ứng giảm."),
      new ConceptQ(T_RATE, "EASY", "Chất xúc tác có vai trò gì trong phản ứng hóa học?",
          "Làm tăng tốc độ phản ứng và không bị tiêu hao sau phản ứng",
          "Làm cân bằng chuyển dịch theo chiều thuận", "Làm tăng hiệu suất lí thuyết của phản ứng",
          "Bị tiêu hao hoàn toàn sau phản ứng",
          "Chất xúc tác làm tăng tốc độ phản ứng, sau phản ứng vẫn còn nguyên về lượng và chất."),
      new ConceptQ(T_HALO, "MEDIUM", "Trong các dung dịch hiđro halogenua, axit nào yếu nhất?",
          "HF", "HCl", "HBr", "HI", "Tính axit tăng dần HF < HCl < HBr < HI; HF là axit yếu."),
      new ConceptQ(T_HALO, "EASY", "Nguyên tố halogen nào có độ âm điện lớn nhất?",
          "Flo", "Clo", "Brom", "Iot", "Flo có độ âm điện lớn nhất (3,98) trong tất cả các nguyên tố."),
      new ConceptQ(T_MOL, "EASY", "Ở điều kiện tiêu chuẩn (0 °C, 1 atm), 1 mol khí bất kì chiếm thể tích bao nhiêu?",
          "22,4 lít", "11,2 lít", "44,8 lít", "2,24 lít", "Ở điều kiện tiêu chuẩn, thể tích mol của chất khí là 22,4 lít."),
      new ConceptQ(T_NS, "EASY", "Khí nào chiếm khoảng 78% thể tích không khí?",
          "N₂", "O₂", "CO₂", "Ar", "Không khí gồm khoảng 78% N₂, 21% O₂, còn lại là Ar, CO₂, hơi nước..."),
      new ConceptQ(T_NS, "EASY", "Khi pha loãng axit sunfuric đặc, cách làm nào đúng?",
          "Rót từ từ axit vào nước và khuấy đều", "Rót từ từ nước vào axit", "Rót nhanh axit vào nước",
          "Đổ đồng thời axit và nước vào cốc",
          "H₂SO₄ đặc tan trong nước tỏa rất nhiều nhiệt; rót nước vào axit sẽ làm nước sôi và bắn axit ra ngoài."),
      new ConceptQ(T_ORG, "EASY", "Chất nào sau đây là hợp chất hữu cơ?",
          "C₂H₅OH", "CO₂", "CaCO₃", "NaHCO₃", "CO₂, muối cacbonat và hiđrocacbonat được xếp vào hợp chất vô cơ."),
      new ConceptQ(T_ORG, "MEDIUM", "Cặp chất nào sau đây là đồng phân của nhau?",
          "C₂H₅OH và CH₃OCH₃", "CH₄ và C₂H₆", "C₂H₄ và C₂H₂", "CH₃COOH và HCOOH",
          "C₂H₅OH và CH₃OCH₃ cùng công thức phân tử C₂H₆O nhưng khác công thức cấu tạo."),
      new ConceptQ(T_HC, "EASY", "Chất nào làm mất màu dung dịch brom ở nhiệt độ thường?",
          "Etilen", "Metan", "Benzen", "Etan", "Etilen có liên kết đôi C=C nên tham gia phản ứng cộng brom."),
      new ConceptQ(T_HC, "EASY", "Công thức chung của dãy đồng đẳng ankan là",
          "CₙH₂ₙ₊₂ (n ≥ 1)", "CₙH₂ₙ (n ≥ 2)", "CₙH₂ₙ₋₂ (n ≥ 2)", "CₙH₂ₙ₋₆ (n ≥ 6)",
          "Ankan là hiđrocacbon no, mạch hở nên có công thức chung CₙH₂ₙ₊₂."),
      new ConceptQ(T_ALC, "MEDIUM", "Chất nào sau đây tác dụng được với dung dịch NaOH?",
          "Phenol (C₆H₅OH)", "Ancol etylic", "Glixerol", "Metan",
          "Phenol có tính axit yếu nên tác dụng với NaOH; ancol không phản ứng với NaOH."),
      new ConceptQ(T_ALC, "EASY", "Glixerol hòa tan Cu(OH)₂ ở nhiệt độ thường tạo dung dịch màu gì?",
          "Xanh lam", "Đỏ gạch", "Tím", "Vàng",
          "Ancol đa chức có các nhóm –OH kề nhau hòa tan Cu(OH)₂ tạo phức màu xanh lam."),
      new ConceptQ(T_ACID, "EASY", "Giấm ăn là dung dịch loãng của axit nào?",
          "Axit axetic", "Axit fomic", "Axit clohiđric", "Axit sunfuric", "Giấm ăn là dung dịch axit axetic 2 – 5%."),
      new ConceptQ(T_ESTER, "MEDIUM", "Thủy phân etyl axetat (CH₃COOC₂H₅) trong dung dịch NaOH thu được",
          "CH₃COONa và C₂H₅OH", "CH₃COOH và C₂H₅ONa", "HCOONa và C₂H₅OH", "CH₃COONa và CH₃OH",
          "CH₃COOC₂H₅ + NaOH → CH₃COONa + C₂H₅OH."),
      new ConceptQ(T_ESTER, "EASY", "Phản ứng thủy phân chất béo trong môi trường kiềm được gọi là",
          "Phản ứng xà phòng hóa", "Phản ứng este hóa", "Phản ứng trùng hợp", "Phản ứng hiđro hóa",
          "Thủy phân chất béo bằng kiềm tạo muối của axit béo (xà phòng) và glixerol."),
      new ConceptQ(T_CARB, "EASY", "Chất nào sau đây thuộc loại monosaccarit?",
          "Glucozơ", "Saccarozơ", "Tinh bột", "Xenlulozơ",
          "Glucozơ là monosaccarit; saccarozơ là đisaccarit; tinh bột và xenlulozơ là polisaccarit."),
      new ConceptQ(T_CARB, "EASY", "Dung dịch iot tạo màu xanh tím với chất nào?",
          "Tinh bột", "Glucozơ", "Saccarozơ", "Xenlulozơ", "Iot tạo hợp chất màu xanh tím với tinh bột."),
      new ConceptQ(T_AMIN, "MEDIUM", "Dung dịch chất nào làm quỳ tím chuyển sang màu xanh?",
          "Metylamin (CH₃NH₂)", "Glyxin", "Anilin", "Axit axetic",
          "Metylamin có tính bazơ mạnh hơn amoniac; anilin có tính bazơ rất yếu, glyxin gần như trung tính."),
      new ConceptQ(T_AMIN, "EASY", "Các gốc α-amino axit trong phân tử protein liên kết với nhau bằng liên kết",
          "peptit", "glicozit", "este", "hiđro", "Liên kết –CO–NH– giữa hai gốc α-amino axit gọi là liên kết peptit."),
      new ConceptQ(T_POLY, "MEDIUM", "Polime nào sau đây được điều chế bằng phản ứng trùng hợp?",
          "Polietilen (PE)", "Nilon-6,6", "Tơ lapsan", "Xenlulozơ",
          "PE được trùng hợp từ etilen; nilon-6,6 và tơ lapsan điều chế bằng trùng ngưng; xenlulozơ là polime thiên nhiên."),
      new ConceptQ(T_POLY, "EASY", "Monome dùng để điều chế PVC là",
          "CH₂=CHCl", "CH₂=CH₂", "CH₂=CH–CH₃", "C₆H₅–CH=CH₂", "PVC là poli(vinyl clorua), trùng hợp từ vinyl clorua CH₂=CHCl."),
      new ConceptQ(T_ELEC, "MEDIUM", "Trong pin điện hóa Zn – Cu, điện cực âm (anot) là",
          "Thanh Zn", "Thanh Cu", "Cầu muối", "Dung dịch CuSO₄",
          "Zn có tính khử mạnh hơn Cu nên bị oxi hóa: Zn → Zn²⁺ + 2e; thanh Zn là cực âm."),
      new ConceptQ(T_ELEC, "MEDIUM", "Điện phân dung dịch CuSO₄ với điện cực trơ, ở catot thu được",
          "Kim loại Cu", "Khí O₂", "Khí H₂", "Khí SO₂",
          "Ở catot ion Cu²⁺ bị khử: Cu²⁺ + 2e → Cu; khí O₂ thoát ra ở anot."),
      new ConceptQ(T_METAL, "EASY", "Kim loại nào dẫn điện tốt nhất?",
          "Bạc (Ag)", "Đồng (Cu)", "Nhôm (Al)", "Sắt (Fe)", "Thứ tự dẫn điện: Ag > Cu > Au > Al > Fe."),
      new ConceptQ(T_METAL, "MEDIUM",
          "Để bảo vệ vỏ tàu biển bằng thép theo phương pháp điện hóa, người ta gắn vào vỏ tàu các khối kim loại nào?",
          "Kẽm (Zn)", "Đồng (Cu)", "Chì (Pb)", "Thiếc (Sn)",
          "Zn hoạt động mạnh hơn Fe nên bị ăn mòn thay cho vỏ tàu (Zn đóng vai trò cực âm)."));

  private static final String[][] ASSIGNMENT_TEMPLATES = {
      {"Bài tập về nhà", "Hoàn thành các bài tập cuối bài trong sách giáo khoa, trình bày lời giải đầy đủ vào vở bài tập."},
      {"Phiếu học tập", "Làm phiếu học tập số {n}, ghi rõ lời giải và đơn vị của các đại lượng; nộp lại cho giáo viên vào tiết sau."},
      {"Ôn tập trắc nghiệm", "Luyện tập ít nhất 20 câu trắc nghiệm của chủ đề trên hệ thống ChemLab, đạt tối thiểu 70% số câu đúng."},
      {"Báo cáo thực hành", "Viết báo cáo thí nghiệm gồm: mục đích, hóa chất – dụng cụ, cách tiến hành, hiện tượng quan sát được và giải thích."},
      {"Tìm hiểu ứng dụng", "Sưu tầm tư liệu về ứng dụng thực tế liên quan đến chủ đề, trình bày ngắn gọn trong một trang A4."}};

  // ---------- Bai hoc ----------
  private record LessonSpec(int grade, String topic, String title, String difficulty, char status, String molecule,
      String intro, String remember, String[] points) {}

  private static LessonSpec lesson(int grade, String topic, String title, String difficulty, char status,
      String molecule, String intro, String remember, String... points) {
    return new LessonSpec(grade, topic, title, difficulty, status, molecule, intro, remember, points);
  }

  private static final String TITLE_HX = "Hiđro halogenua và muối halogenua";
  private static final String TITLE_BENZEN = "Benzen và hiđrocacbon thơm";

  private static final Map<String, String> REJECT_NOTES = Map.of(
      TITLE_HX, "Nội dung còn sơ sài: cần bổ sung phương trình minh họa cho từng tính chất và bảng so sánh tính axit của các HX.",
      TITLE_BENZEN, "Thiếu phần so sánh khả năng phản ứng thế và phản ứng cộng; cần thêm ví dụ về toluen và stiren.");

  /** status: A = da duyet, P = cho duyet, R = bi tu choi. */
  private static final List<LessonSpec> LESSONS = List.of(
      // ===== Lop 10 =====
      lesson(10, T_ATOM, "Thành phần cấu tạo của nguyên tử", "EASY", 'A', null,
          "Nguyên tử là hạt vô cùng nhỏ, trung hòa về điện, gồm hạt nhân mang điện dương ở tâm và lớp vỏ electron mang điện âm chuyển động xung quanh.",
          "Khối lượng nguyên tử tập trung gần như toàn bộ ở hạt nhân vì khối lượng electron rất nhỏ.",
          "<strong>Proton (p):</strong> nằm trong hạt nhân, mang điện tích +1, khối lượng xấp xỉ 1 amu.",
          "<strong>Nơtron (n):</strong> nằm trong hạt nhân, không mang điện, khối lượng xấp xỉ 1 amu.",
          "<strong>Electron (e):</strong> chuyển động ở lớp vỏ, mang điện tích −1, khối lượng chỉ bằng khoảng 1/1840 khối lượng proton.",
          "Trong nguyên tử trung hòa: số proton = số electron = số hiệu nguyên tử Z; số khối A = Z + N."),
      lesson(10, T_ATOM, "Lớp và phân lớp electron", "MEDIUM", 'A', null,
          "Các electron trong nguyên tử được sắp xếp thành từng lớp và phân lớp theo mức năng lượng từ thấp đến cao.",
          "Nguyên tử có 1, 2, 3 electron lớp ngoài cùng thường là kim loại; có 5, 6, 7 electron lớp ngoài cùng thường là phi kim.",
          "Lớp electron thứ n (n = 1, 2, 3, ...) chứa tối đa 2n² electron.",
          "Các phân lớp s, p, d, f chứa tối đa lần lượt 2, 6, 10, 14 electron.",
          "Thứ tự điền electron theo mức năng lượng: 1s 2s 2p 3s 3p 4s 3d 4p 5s ...",
          "Ví dụ: Na (Z = 11) có cấu hình 1s² 2s² 2p⁶ 3s¹, có 1 electron ở lớp ngoài cùng."),
      lesson(10, T_ATOM, "Đồng vị và nguyên tử khối trung bình", "MEDIUM", 'A', null,
          "Các nguyên tử của cùng một nguyên tố có thể có số nơtron khác nhau; chúng được gọi là các đồng vị.",
          "Các đồng vị của cùng một nguyên tố có tính chất hóa học gần như giống nhau vì có cùng cấu hình electron.",
          "Đồng vị là những nguyên tử có cùng số proton nhưng khác số nơtron, do đó khác số khối.",
          "Ví dụ: clo có hai đồng vị bền là ³⁵Cl (khoảng 75,8%) và ³⁷Cl (khoảng 24,2%).",
          "Nguyên tử khối trung bình: Ā = (A₁·x₁ + A₂·x₂ + ...) / 100, với x là phần trăm số nguyên tử của mỗi đồng vị.",
          "Với clo: Ā ≈ (35 × 75,8 + 37 × 24,2) / 100 ≈ 35,5."),
      lesson(10, T_PT, "Cấu tạo bảng tuần hoàn các nguyên tố hóa học", "EASY", 'A', null,
          "Bảng tuần hoàn sắp xếp các nguyên tố theo chiều tăng dần của điện tích hạt nhân, giúp dự đoán tính chất của nguyên tố.",
          "Biết vị trí của nguyên tố (ô, chu kì, nhóm) có thể suy ra cấu hình electron và ngược lại.",
          "<strong>Ô nguyên tố:</strong> số thứ tự của ô bằng số hiệu nguyên tử Z.",
          "<strong>Chu kì:</strong> gồm các nguyên tố có cùng số lớp electron; số thứ tự chu kì bằng số lớp electron.",
          "<strong>Nhóm A:</strong> gồm các nguyên tố s và p; số thứ tự nhóm A bằng số electron lớp ngoài cùng.",
          "Bảng tuần hoàn có 7 chu kì, 8 nhóm A và 8 nhóm B."),
      lesson(10, T_PT, "Xu hướng biến đổi tính chất trong bảng tuần hoàn", "MEDIUM", 'A', null,
          "Tính chất của các nguyên tố biến đổi tuần hoàn theo chiều tăng của điện tích hạt nhân.",
          "Flo là nguyên tố có độ âm điện lớn nhất; trong mỗi chu kì (trừ chu kì 1), kim loại kiềm đứng đầu và có tính kim loại mạnh nhất.",
          "Trong một chu kì, từ trái sang phải: bán kính nguyên tử giảm, độ âm điện tăng, tính kim loại giảm và tính phi kim tăng.",
          "Trong một nhóm A, từ trên xuống dưới: bán kính nguyên tử tăng, độ âm điện giảm, tính kim loại tăng.",
          "Trong một chu kì, tính bazơ của oxit và hiđroxit giảm dần, tính axit tăng dần từ trái sang phải.",
          "Ví dụ ở chu kì 3: NaOH là bazơ mạnh, Mg(OH)₂ là bazơ yếu, Al(OH)₃ là hiđroxit lưỡng tính."),
      lesson(10, T_BOND, "Liên kết hiđro và tương tác van der Waals", "MEDIUM", 'A', "H2O",
          "Ngoài liên kết cộng hóa trị và liên kết ion, giữa các phân tử còn tồn tại những tương tác yếu hơn nhưng quyết định nhiều tính chất vật lí của chất.",
          "Liên kết hiđro yếu hơn nhiều so với liên kết cộng hóa trị nhưng mạnh hơn tương tác van der Waals.",
          "Liên kết hiđro hình thành giữa nguyên tử H (đã liên kết với F, O, N) và một nguyên tử F, O hoặc N khác còn cặp electron tự do.",
          "Liên kết hiđro làm nước có nhiệt độ sôi cao bất thường (100 °C) so với H₂S (khoảng −60 °C).",
          "Tương tác van der Waals là lực hút yếu giữa các phân tử, tăng khi khối lượng và kích thước phân tử tăng.",
          "Nước đá có cấu trúc tinh thể rỗng nhờ liên kết hiđro nên nhẹ hơn nước lỏng."),
      lesson(10, T_REDOX, "Số oxi hóa và cách xác định", "EASY", 'A', null,
          "Số oxi hóa là điện tích quy ước của nguyên tử trong phân tử khi giả định các liên kết đều là liên kết ion.",
          "Chất khử là chất nhường electron (số oxi hóa tăng); chất oxi hóa là chất nhận electron (số oxi hóa giảm).",
          "Số oxi hóa của nguyên tố trong đơn chất bằng 0.",
          "Trong hợp chất, H thường có số oxi hóa +1, O thường có số oxi hóa −2 (trừ một số trường hợp như H₂O₂, OF₂).",
          "Tổng số oxi hóa của các nguyên tử trong phân tử bằng 0; trong ion bằng điện tích của ion.",
          "Ví dụ: trong H₂SO₄, gọi số oxi hóa của S là x: 2(+1) + x + 4(−2) = 0 ⇒ x = +6."),
      lesson(10, T_REDOX, "Lập phương trình phản ứng oxi hóa – khử bằng phương pháp thăng bằng electron", "HARD", 'P', null,
          "Phương pháp thăng bằng electron dựa trên nguyên tắc: tổng số electron chất khử nhường bằng tổng số electron chất oxi hóa nhận.",
          "Luôn kiểm tra lại số nguyên tử của từng nguyên tố ở hai vế sau khi cân bằng.",
          "Bước 1: Xác định số oxi hóa, tìm chất khử và chất oxi hóa.",
          "Bước 2: Viết quá trình oxi hóa và quá trình khử.",
          "Bước 3: Tìm hệ số sao cho số electron nhường bằng số electron nhận.",
          "Bước 4: Đặt hệ số vào phương trình và kiểm tra số nguyên tử hai vế.",
          "Ví dụ: 4NH₃ + 5O₂ → 4NO + 6H₂O (mỗi N từ −3 lên +2 nhường 5e; mỗi phân tử O₂ nhận 4e)."),
      lesson(10, T_ENERGY, "Biến thiên enthalpy của phản ứng", "MEDIUM", 'A', "CO2",
          "Mọi phản ứng hóa học đều kèm theo sự trao đổi năng lượng với môi trường, thường dưới dạng nhiệt.",
          "Enthalpy tạo thành chuẩn của đơn chất bền vững nhất bằng 0.",
          "Biến thiên enthalpy chuẩn Δ<sub>r</sub>H°<sub>298</sub> là nhiệt lượng tỏa ra hoặc thu vào của phản ứng ở điều kiện chuẩn (1 bar, 25 °C).",
          "Phản ứng tỏa nhiệt có Δ<sub>r</sub>H < 0; phản ứng thu nhiệt có Δ<sub>r</sub>H > 0.",
          "Tính từ enthalpy tạo thành: Δ<sub>r</sub>H°<sub>298</sub> = ΣΔ<sub>f</sub>H°<sub>298</sub>(sản phẩm) − ΣΔ<sub>f</sub>H°<sub>298</sub>(chất đầu).",
          "Ví dụ: CH₄ + 2O₂ → CO₂ + 2H₂O có Δ<sub>r</sub>H°<sub>298</sub> ≈ −890 kJ, là phản ứng tỏa nhiệt mạnh."),
      lesson(10, T_RATE, "Tốc độ phản ứng và các yếu tố ảnh hưởng", "EASY", 'A', null,
          "Tốc độ phản ứng cho biết phản ứng xảy ra nhanh hay chậm, được đo bằng biến thiên nồng độ của một chất trong một đơn vị thời gian.",
          "Muốn bảo quản thực phẩm lâu hơn, người ta làm lạnh để giảm tốc độ các phản ứng phân hủy.",
          "<strong>Nồng độ:</strong> nồng độ chất phản ứng tăng thì tốc độ phản ứng tăng.",
          "<strong>Nhiệt độ:</strong> nhiệt độ tăng thì tốc độ phản ứng tăng (quy tắc Van't Hoff: tăng 10 °C, tốc độ thường tăng 2 – 4 lần).",
          "<strong>Diện tích bề mặt:</strong> chất rắn càng nhỏ, diện tích tiếp xúc càng lớn thì phản ứng càng nhanh.",
          "<strong>Áp suất:</strong> với phản ứng có chất khí, tăng áp suất làm tốc độ phản ứng tăng.",
          "<strong>Chất xúc tác:</strong> làm tăng tốc độ phản ứng nhưng không bị tiêu hao sau phản ứng."),
      lesson(10, T_HALO, "Tính chất của các nguyên tố halogen", "MEDIUM", 'A', null,
          "Nhóm halogen (nhóm VIIA) gồm flo, clo, brom, iot; nguyên tử có 7 electron lớp ngoài cùng nên dễ nhận thêm 1 electron.",
          "Trong hợp chất, flo chỉ có số oxi hóa −1 vì là nguyên tố có độ âm điện lớn nhất.",
          "Tính oxi hóa giảm dần theo thứ tự F₂ > Cl₂ > Br₂ > I₂.",
          "Ở điều kiện thường: F₂ là khí màu lục nhạt, Cl₂ là khí màu vàng lục, Br₂ là chất lỏng màu nâu đỏ, I₂ là chất rắn màu đen tím.",
          "Clo tác dụng với nước: Cl₂ + H₂O ⇌ HCl + HClO.",
          "Halogen mạnh hơn đẩy halogen yếu hơn ra khỏi dung dịch muối: Cl₂ + 2NaBr → 2NaCl + Br₂."),
      lesson(10, T_HALO, TITLE_HX, "MEDIUM", 'R', null,
          "Hiđro halogenua (HX) là các khí tan tốt trong nước tạo thành dung dịch axit halogenhiđric.",
          "Muối NaCl là nguồn nguyên liệu chính để sản xuất clo, xút và axit clohiđric.",
          "Tính axit tăng dần: HF < HCl < HBr < HI; HF là axit yếu.",
          "Tính khử của ion halogenua tăng dần: F⁻ < Cl⁻ < Br⁻ < I⁻.",
          "Nhận biết ion halogenua bằng dung dịch AgNO₃: AgCl kết tủa trắng, AgBr vàng nhạt, AgI vàng; AgF tan.",
          "Axit HF ăn mòn thủy tinh nên được dùng để khắc chữ lên thủy tinh."),
      lesson(10, T_MOL, "Mol, khối lượng mol và thể tích mol khí", "EASY", 'A', null,
          "Mol là lượng chất chứa 6,022 × 10²³ hạt vi mô (nguyên tử, phân tử, ion); con số này gọi là hằng số Avogadro.",
          "Luôn đổi các đại lượng về số mol trước khi tính theo phương trình hóa học.",
          "Khối lượng mol M (g/mol) là khối lượng của 1 mol chất, có giá trị bằng tổng nguyên tử khối trong công thức.",
          "Liên hệ giữa khối lượng và số mol: n = m / M.",
          "Ở điều kiện tiêu chuẩn (0 °C, 1 atm), 1 mol khí bất kì chiếm 22,4 lít; ở điều kiện chuẩn (25 °C, 1 bar) là 24,79 lít.",
          "Ví dụ: 9 gam nước có n = 9 / 18 = 0,5 mol."),
      // ===== Lop 11 =====
      lesson(11, T_EQ, "Hằng số cân bằng và nguyên lí Le Chatelier", "MEDIUM", 'A', "N2",
          "Phản ứng thuận nghịch đạt trạng thái cân bằng khi tốc độ phản ứng thuận bằng tốc độ phản ứng nghịch.",
          "Trong tổng hợp NH₃ (ΔH < 0), người ta dùng áp suất cao, nhiệt độ vừa phải và xúc tác sắt.",
          "Với phản ứng aA + bB ⇌ cC + dD: K<sub>C</sub> = [C]<sup>c</sup>[D]<sup>d</sup> / ([A]<sup>a</sup>[B]<sup>b</sup>).",
          "Nguyên lí Le Chatelier: khi chịu tác động từ bên ngoài, cân bằng chuyển dịch theo chiều làm giảm tác động đó.",
          "Tăng nhiệt độ, cân bằng chuyển dịch theo chiều thu nhiệt; tăng áp suất, cân bằng chuyển dịch theo chiều giảm số mol khí.",
          "Chất xúc tác không làm chuyển dịch cân bằng, chỉ giúp hệ nhanh đạt tới trạng thái cân bằng."),
      lesson(11, T_EQ, "Sự điện li và pH của dung dịch", "MEDIUM", 'A', null,
          "Chất điện li khi tan trong nước phân li thành các ion; nhờ đó dung dịch dẫn được điện.",
          "Chất chỉ thị như quỳ tím, phenolphtalein giúp xác định nhanh môi trường của dung dịch.",
          "Chất điện li mạnh (HCl, NaOH, NaCl, ...) phân li hoàn toàn; chất điện li yếu (CH₃COOH, NH₃, ...) phân li một phần.",
          "pH = −lg[H⁺]; dung dịch trung tính có pH = 7, axit có pH < 7, bazơ có pH > 7.",
          "Ở 25 °C, tích số ion của nước [H⁺][OH⁻] = 10⁻¹⁴.",
          "Ví dụ: dung dịch HCl 0,01 M có [H⁺] = 10⁻² M nên pH = 2."),
      lesson(11, T_NS, "Nitơ và amoniac", "EASY", 'A', "NH3",
          "Nitơ chiếm khoảng 78% thể tích không khí; phân tử N₂ có liên kết ba bền vững nên khá trơ ở nhiệt độ thường.",
          "Liên kết ba N≡N rất bền là lí do nitơ kém hoạt động ở nhiệt độ thường.",
          "Amoniac (NH₃) là khí không màu, mùi khai, tan rất nhiều trong nước tạo dung dịch có tính bazơ yếu.",
          "NH₃ làm quỳ tím ẩm hóa xanh và tác dụng với axit tạo muối amoni: NH₃ + HCl → NH₄Cl.",
          "Tổng hợp amoniac trong công nghiệp: N₂ + 3H₂ ⇌ 2NH₃ (xúc tác Fe, nhiệt độ và áp suất cao).",
          "Amoniac được dùng để sản xuất phân đạm, axit nitric và làm chất làm lạnh."),
      lesson(11, T_NS, "Axit sunfuric và muối sunfat", "MEDIUM", 'A', null,
          "Axit sunfuric (H₂SO₄) là hóa chất hàng đầu trong công nghiệp, dùng để sản xuất phân bón, chất tẩy rửa và nhiều hóa chất khác.",
          "H₂SO₄ đặc, nguội làm thụ động hóa nhôm, sắt và crom.",
          "H₂SO₄ loãng là axit mạnh: làm quỳ tím hóa đỏ, tác dụng với kim loại đứng trước H, bazơ, oxit bazơ và muối.",
          "H₂SO₄ đặc có tính oxi hóa mạnh và tính háo nước: làm than hóa đường, giấy, vải.",
          "Khi pha loãng phải rót từ từ axit vào nước và khuấy đều, tuyệt đối không làm ngược lại.",
          "Nhận biết ion sunfat bằng dung dịch BaCl₂: tạo kết tủa trắng BaSO₄ không tan trong axit."),
      lesson(11, T_ORG, "Công thức phân tử và công thức cấu tạo của hợp chất hữu cơ", "EASY", 'A', null,
          "Hợp chất hữu cơ là hợp chất của cacbon (trừ CO, CO₂, muối cacbonat, xianua, cacbua, ...).",
          "Trong hợp chất hữu cơ, cacbon luôn có hóa trị IV.",
          "Công thức phân tử cho biết số nguyên tử của mỗi nguyên tố trong phân tử, ví dụ C₂H₆O.",
          "Công thức cấu tạo cho biết thứ tự và cách thức liên kết giữa các nguyên tử trong phân tử.",
          "Đồng phân là những chất có cùng công thức phân tử nhưng khác công thức cấu tạo, ví dụ C₂H₅OH và CH₃OCH₃.",
          "Đồng đẳng là những chất có cấu tạo và tính chất tương tự nhau, thành phần phân tử hơn kém nhau một hay nhiều nhóm CH₂."),
      lesson(11, T_HC, "Ankan", "EASY", 'A', "CH4",
          "Ankan là hiđrocacbon no, mạch hở, chỉ chứa liên kết đơn, có công thức chung CₙH₂ₙ₊₂ (n ≥ 1).",
          "Ankan khá trơ về mặt hóa học vì các liên kết C–C và C–H đều bền.",
          "Metan (CH₄) là ankan đơn giản nhất, là thành phần chính của khí thiên nhiên và khí biogas.",
          "Phản ứng đặc trưng của ankan là phản ứng thế với halogen khi chiếu sáng: CH₄ + Cl₂ → CH₃Cl + HCl.",
          "Ankan cháy tỏa nhiều nhiệt nên được dùng làm nhiên liệu: CH₄ + 2O₂ → CO₂ + 2H₂O.",
          "Ankan không làm mất màu dung dịch brom và dung dịch KMnO₄ ở điều kiện thường."),
      lesson(11, T_HC, "Anken và ankin", "MEDIUM", 'A', null,
          "Anken chứa một liên kết đôi C=C, ankin chứa một liên kết ba C≡C trong phân tử; đây là các hiđrocacbon không no.",
          "Dùng dung dịch brom để phân biệt ankan với anken, ankin.",
          "Công thức chung: anken CₙH₂ₙ (n ≥ 2), ankin CₙH₂ₙ₋₂ (n ≥ 2).",
          "Phản ứng đặc trưng là phản ứng cộng: C₂H₄ + Br₂ → C₂H₄Br₂, làm mất màu dung dịch brom.",
          "Etilen trùng hợp tạo polietilen (PE), một loại nhựa rất phổ biến.",
          "Axetilen (C₂H₂) cháy trong oxi cho ngọn lửa rất nóng, được dùng trong đèn xì hàn cắt kim loại."),
      lesson(11, T_HC, TITLE_BENZEN, "HARD", 'R', null,
          "Benzen (C₆H₆) có cấu tạo vòng sáu cạnh đều, phẳng, với hệ electron π liên hợp bền vững.",
          "Hiđrocacbon thơm vừa có tính chất của hiđrocacbon no (phản ứng thế) vừa có tính chất của hiđrocacbon không no (phản ứng cộng).",
          "Benzen dễ tham gia phản ứng thế (với Br₂ có xúc tác Fe, với HNO₃ đặc có H₂SO₄ đặc).",
          "Benzen khó tham gia phản ứng cộng và không làm mất màu dung dịch brom.",
          "Benzen là chất lỏng không màu, không tan trong nước và độc."),
      lesson(11, T_ALC, "Ancol: cấu tạo và tính chất", "MEDIUM", 'A', null,
          "Ancol là hợp chất hữu cơ có nhóm hiđroxyl (–OH) liên kết trực tiếp với nguyên tử cacbon no.",
          "Ancol không tác dụng với dung dịch NaOH, khác với phenol.",
          "Ancol etylic (C₂H₅OH) tan vô hạn trong nước nhờ liên kết hiđro với nước.",
          "Ancol tác dụng với kim loại kiềm giải phóng khí H₂: 2C₂H₅OH + 2Na → 2C₂H₅ONa + H₂.",
          "Glixerol (C₃H₅(OH)₃) hòa tan Cu(OH)₂ tạo dung dịch màu xanh lam.",
          "Ancol etylic được sản xuất bằng cách lên men tinh bột hoặc hiđrat hóa etilen."),
      lesson(11, T_ACID, "Axit axetic", "MEDIUM", 'A', null,
          "Axit axetic (CH₃COOH) là axit cacboxylic quen thuộc, là thành phần chính của giấm ăn (nồng độ khoảng 2 – 5%).",
          "Giấm có thể dùng để tẩy cặn đá vôi trong ấm đun nước nhờ phản ứng với CaCO₃.",
          "Axit axetic là axit yếu, làm quỳ tím hóa đỏ.",
          "Tác dụng với kim loại, bazơ, oxit bazơ và muối cacbonat: 2CH₃COOH + CaCO₃ → (CH₃COO)₂Ca + CO₂ + H₂O.",
          "Phản ứng este hóa: CH₃COOH + C₂H₅OH ⇌ CH₃COOC₂H₅ + H₂O (xúc tác H₂SO₄ đặc, đun nóng)."),
      // ===== Lop 12 =====
      lesson(12, T_ESTER, "Este và phản ứng thủy phân", "MEDIUM", 'A', null,
          "Este là sản phẩm thu được khi thay nhóm –OH của axit cacboxylic bằng nhóm –OR'; nhiều este có mùi thơm của hoa quả.",
          "Tên este = tên gốc hiđrocacbon của ancol + tên gốc axit (đuôi -at), ví dụ etyl axetat.",
          "Công thức chung của este no, đơn chức, mạch hở: CₙH₂ₙO₂ (n ≥ 2).",
          "Thủy phân trong môi trường axit là phản ứng thuận nghịch.",
          "Thủy phân trong môi trường kiềm (phản ứng xà phòng hóa) là phản ứng một chiều: CH₃COOC₂H₅ + NaOH → CH₃COONa + C₂H₅OH.",
          "Isoamyl axetat có mùi chuối chín, etyl butirat có mùi dứa."),
      lesson(12, T_ESTER, "Chất béo và xà phòng", "EASY", 'A', null,
          "Chất béo là trieste của glixerol với các axit béo, gọi chung là triglixerit.",
          "Chất béo không tan trong nước, nhẹ hơn nước và tan tốt trong dung môi hữu cơ.",
          "Chất béo chứa nhiều gốc axit béo no thường ở thể rắn (mỡ động vật); chứa nhiều gốc không no thường ở thể lỏng (dầu thực vật).",
          "Xà phòng hóa chất béo bằng NaOH thu được muối của axit béo (xà phòng) và glixerol.",
          "Hiđro hóa chất béo lỏng tạo chất béo rắn, dùng để sản xuất bơ nhân tạo."),
      lesson(12, T_CARB, "Glucozơ, saccarozơ, tinh bột và xenlulozơ", "MEDIUM", 'P', null,
          "Cacbohiđrat là hợp chất hữu cơ tạp chức, thường có công thức chung Cₙ(H₂O)ₘ.",
          "Thủy phân hoàn toàn tinh bột hoặc xenlulozơ đều thu được glucozơ.",
          "Monosaccarit: glucozơ, fructozơ (C₆H₁₂O₆); glucozơ có phản ứng tráng bạc.",
          "Đisaccarit: saccarozơ (C₁₂H₂₂O₁₁), có nhiều trong mía và củ cải đường.",
          "Polisaccarit: tinh bột và xenlulozơ ((C₆H₁₀O₅)ₙ); tinh bột tạo màu xanh tím với dung dịch iot.",
          "Glucozơ và saccarozơ đều hòa tan Cu(OH)₂ ở nhiệt độ thường tạo dung dịch màu xanh lam."),
      lesson(12, T_AMIN, "Amin, amino axit và protein", "MEDIUM", 'A', null,
          "Amin là dẫn xuất của amoniac khi thay nguyên tử H bằng gốc hiđrocacbon; amino axit chứa đồng thời nhóm –NH₂ và nhóm –COOH.",
          "Phản ứng màu biure (với Cu(OH)₂ tạo màu tím) dùng để nhận biết protein.",
          "Metylamin, etylamin làm quỳ tím hóa xanh; anilin có tính bazơ rất yếu, không làm đổi màu quỳ tím.",
          "Anilin tác dụng với nước brom tạo kết tủa trắng 2,4,6-tribromanilin.",
          "Amino axit có tính lưỡng tính; glyxin là H₂N–CH₂–COOH.",
          "Protein được tạo thành từ các gốc α-amino axit nối với nhau bằng liên kết peptit; protein bị đông tụ khi đun nóng."),
      lesson(12, T_POLY, "Polime và vật liệu polime", "EASY", 'A', null,
          "Polime là những hợp chất có phân tử khối rất lớn, do nhiều mắt xích liên kết với nhau tạo nên.",
          "Nên hạn chế dùng đồ nhựa dùng một lần vì polime tổng hợp rất khó phân hủy trong tự nhiên.",
          "Phản ứng trùng hợp: nhiều phân tử nhỏ có liên kết bội kết hợp thành polime, ví dụ etilen → PE, vinyl clorua → PVC.",
          "Phản ứng trùng ngưng: kết hợp nhiều phân tử nhỏ đồng thời giải phóng phân tử nhỏ như H₂O, ví dụ tạo nilon-6,6.",
          "Vật liệu polime gồm chất dẻo, tơ, cao su và keo dán."),
      lesson(12, T_ELEC, "Pin điện hóa và dãy điện hóa của kim loại", "HARD", 'A', null,
          "Pin điện hóa biến năng lượng của phản ứng oxi hóa – khử thành năng lượng điện.",
          "Quy tắc α: chất oxi hóa mạnh hơn tác dụng với chất khử mạnh hơn tạo ra chất oxi hóa và chất khử yếu hơn.",
          "Trong pin Zn – Cu: Zn là cực âm (anot) bị oxi hóa Zn → Zn²⁺ + 2e; Cu là cực dương (catot) nơi Cu²⁺ + 2e → Cu.",
          "Cầu muối giúp trung hòa điện tích của các dung dịch, duy trì dòng điện.",
          "Dãy điện hóa sắp xếp các cặp oxi hóa – khử theo thế điện cực chuẩn tăng dần: K⁺/K ... Zn²⁺/Zn ... Cu²⁺/Cu ... Ag⁺/Ag.",
          "Suất điện động chuẩn của pin: E°<sub>pin</sub> = E°<sub>catot</sub> − E°<sub>anot</sub>; với pin Zn – Cu là 0,34 − (−0,76) = 1,10 V."),
      lesson(12, T_ELEC, "Điện phân và ứng dụng", "HARD", 'P', null,
          "Điện phân là quá trình oxi hóa – khử xảy ra trên bề mặt điện cực khi cho dòng điện một chiều đi qua chất điện li nóng chảy hoặc dung dịch.",
          "Mạ điện, tinh chế kim loại và sản xuất xút – clo đều là ứng dụng quan trọng của điện phân.",
          "Ở catot (cực âm) xảy ra sự khử; ở anot (cực dương) xảy ra sự oxi hóa.",
          "Điện phân nóng chảy Al₂O₃ dùng để sản xuất nhôm; điện phân nóng chảy NaCl dùng để điều chế natri.",
          "Điện phân dung dịch CuSO₄ với điện cực trơ: catot thu được Cu, anot thoát khí O₂.",
          "Định luật Faraday: m = A·I·t / (n·F), với F = 96 500 C/mol."),
      lesson(12, T_METAL, "Tính chất chung của kim loại", "EASY", 'A', null,
          "Kim loại có tính chất vật lí chung là dẻo, dẫn điện, dẫn nhiệt và có ánh kim, do các electron tự do trong mạng tinh thể gây ra.",
          "Thủy ngân là kim loại duy nhất ở thể lỏng ở điều kiện thường.",
          "Tính chất hóa học chung của kim loại là tính khử: M → Mⁿ⁺ + ne.",
          "Kim loại tác dụng với phi kim, dung dịch axit, nước (kim loại kiềm, kiềm thổ) và dung dịch muối.",
          "Bạc dẫn điện tốt nhất, sau đó đến đồng, vàng, nhôm; vonfram có nhiệt độ nóng chảy cao nhất.",
          "Kim loại mạnh hơn đẩy kim loại yếu hơn ra khỏi dung dịch muối: Fe + CuSO₄ → FeSO₄ + Cu."),
      lesson(12, T_METAL, "Ăn mòn kim loại và cách chống ăn mòn", "MEDIUM", 'P', null,
          "Ăn mòn kim loại là sự phá hủy kim loại hoặc hợp kim do tác dụng của các chất trong môi trường.",
          "Sắt tây (sắt tráng thiếc) khi bị xước sâu thì sắt bị ăn mòn nhanh hơn vì sắt hoạt động mạnh hơn thiếc.",
          "Ăn mòn hóa học: kim loại phản ứng trực tiếp với chất oxi hóa, không phát sinh dòng điện.",
          "Ăn mòn điện hóa: xảy ra khi hai điện cực khác nhau tiếp xúc nhau trong dung dịch chất điện li; kim loại mạnh hơn bị ăn mòn.",
          "Bảo vệ bề mặt: sơn, mạ, bôi dầu mỡ để ngăn kim loại tiếp xúc với môi trường.",
          "Bảo vệ điện hóa: gắn khối kẽm vào vỏ tàu thép, kẽm bị ăn mòn thay cho sắt."));
}
