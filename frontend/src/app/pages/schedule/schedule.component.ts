import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { TranslateModule, TranslateService } from '@ngx-translate/core';
import { AuthService } from '../../services/auth.service';
import { ScheduleService } from '../../services/schedule.service';
import { TeacherService } from '../../services/teacher.service';
import { ClassRoom, ClassSchedule, ClassScheduleRequest, DayOfWeek, ScheduleOptions } from '../../models/models';

const DAYS: DayOfWeek[] = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];

/** 'mine' = lich day cua giao vien (tat ca lop, chi xem); so = id lop dang xem / quan ly. */
type ScheduleView = 'mine' | number;

/**
 * Thoi khoa bieu hang tuan (Thu Hai - Chu Nhat).
 *  - Hoc sinh: xem thoi khoa bieu lop minh (chi doc).
 *  - Giao vien: xem lich day cua minh hoac chon mot lop duoc phan cong de them / sua / xoa tiet.
 *  - Quan tri vien: chon bat ky lop nao de quan ly.
 * Backend kiem tra lai moi quy tac (chong gio, giao vien / bai hoc thuoc lop, quyen theo lop).
 */
@Component({
  selector: 'app-schedule',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, MatIconModule, MatProgressSpinnerModule, TranslateModule],
  template: `
    <div class="page-wrapper">
      <div class="page-header">
        <div class="header-icon"><mat-icon>calendar_month</mat-icon></div>
        <div class="header-text">
          <h1>{{ 'SCHEDULE.TITLE' | translate }}</h1>
          @if (isStudent) {
            @if (currentUser?.className) {
              <p>{{ 'SCHEDULE.SUBTITLE_STUDENT' | translate:{ name: currentUser?.className } }}</p>
            }
          } @else {
            <p>{{ 'SCHEDULE.SUBTITLE_MANAGE' | translate }}</p>
          }
        </div>
        @if (canEdit) {
          <button class="btn-primary header-btn" (click)="openCreate()">
            <mat-icon>add</mat-icon> {{ 'SCHEDULE.ADD_SLOT' | translate }}
          </button>
        }
      </div>

      @if (!isStudent) {
        @if (classes.length > 0 || isTeacher) {
          <div class="class-chips">
            @if (isTeacher) {
              <button class="chip" [class.active]="view === 'mine'" (click)="selectView('mine')">
                <mat-icon>person</mat-icon> {{ 'SCHEDULE.MY_TEACHING' | translate }}
              </button>
            }
            @for (c of classes; track c.id) {
              <button class="chip" [class.active]="view === c.id" (click)="selectView(c.id)">
                <mat-icon>groups</mat-icon> {{ c.name }}
              </button>
            }
          </div>
        }
        @if (view === 'mine') {
          <p class="hint"><mat-icon>info</mat-icon> {{ 'SCHEDULE.MY_TEACHING_HINT' | translate }}</p>
        }
        @if (classesLoaded && classes.length === 0) {
          <div class="info-box"><mat-icon>info</mat-icon> {{ 'SCHEDULE.NO_CLASSES' | translate }}</div>
        }
      }

      @if (isStudent && !currentUser?.className) {
        <div class="info-box"><mat-icon>info</mat-icon> {{ 'SCHEDULE.NO_CLASS' | translate }}</div>
      }

      @if (loadError) {
        <div class="error-box"><mat-icon>error_outline</mat-icon> {{ loadError }}</div>
      }

      @if (loading) {
        <div class="loading"><mat-spinner diameter="40"></mat-spinner></div>
      } @else if (showGrid) {
        <div class="week-summary">{{ 'SCHEDULE.SLOTS_COUNT' | translate:{ count: slots.length } }}</div>
        <div class="week-scroll">
          <div class="week-grid">
            @for (day of days; track day) {
              <div class="day-col" [class.today]="day === today">
                <div class="day-head">
                  <span>{{ ('SCHEDULE.DAY_' + day) | translate }}</span>
                  @if (byDay[day].length) { <span class="day-count">{{ byDay[day].length }}</span> }
                </div>
                <div class="day-body">
                  @for (s of byDay[day]; track s.id) {
                    <div class="slot">
                      <div class="slot-time"><mat-icon>schedule</mat-icon> {{ s.startTime }} – {{ s.endTime }}</div>
                      <div class="slot-title">{{ s.title }}</div>
                      @if (view === 'mine') {
                        <div class="slot-line class-line"><mat-icon>groups</mat-icon> {{ 'SCHEDULE.CLASS_LABEL' | translate:{ name: s.className } }}</div>
                      }
                      @if (s.lessonId) {
                        <a class="slot-line lesson-link" [routerLink]="['/lessons', s.lessonId]">
                          <mat-icon>menu_book</mat-icon> <span>{{ s.lessonTitle }}</span>
                        </a>
                      }
                      @if (s.teacherName) {
                        <div class="slot-line"><mat-icon>school</mat-icon> {{ s.teacherName }}</div>
                      }
                      @if (s.room) {
                        <div class="slot-line"><mat-icon>meeting_room</mat-icon> {{ s.room }}</div>
                      }
                      @if (s.note) {
                        <div class="slot-note">{{ s.note }}</div>
                      }
                      @if (canEdit) {
                        <div class="slot-actions">
                          <button class="btn-icon edit" (click)="openEdit(s)" [title]="'COMMON.EDIT' | translate"><mat-icon>edit</mat-icon></button>
                          <button class="btn-icon del" (click)="confirmDelete(s)" [title]="'COMMON.DELETE' | translate"><mat-icon>delete</mat-icon></button>
                        </div>
                      }
                    </div>
                  } @empty {
                    <div class="day-empty">{{ 'SCHEDULE.EMPTY_DAY' | translate }}</div>
                  }
                </div>
              </div>
            }
          </div>
        </div>
        @if (slots.length === 0) {
          <div class="empty-state">{{ 'SCHEDULE.EMPTY_WEEK' | translate }}</div>
        }
      }

      <!-- Them / sua tiet hoc -->
      @if (showModal) {
        <div class="modal-overlay" (click)="showModal = false">
          <div class="modal" (click)="$event.stopPropagation()">
            <h2>{{ (editingId ? 'SCHEDULE.EDIT_SLOT' : 'SCHEDULE.ADD_SLOT') | translate }}
              @if (options) { <span class="modal-class">· {{ options.className }}</span> }
            </h2>
            <div class="form-row three">
              <div class="form-group">
                <label>{{ 'SCHEDULE.LABEL_DAY' | translate }}</label>
                <select [(ngModel)]="form.dayOfWeek">
                  @for (d of days; track d) { <option [ngValue]="d">{{ ('SCHEDULE.DAY_' + d) | translate }}</option> }
                </select>
              </div>
              <div class="form-group">
                <label>{{ 'SCHEDULE.LABEL_START' | translate }}</label>
                <input type="time" [(ngModel)]="form.startTime" />
              </div>
              <div class="form-group">
                <label>{{ 'SCHEDULE.LABEL_END' | translate }}</label>
                <input type="time" [(ngModel)]="form.endTime" />
              </div>
            </div>
            <div class="form-group">
              <label>{{ 'SCHEDULE.LABEL_TITLE' | translate }}</label>
              <input [(ngModel)]="form.title" [placeholder]="'SCHEDULE.PH_TITLE' | translate" maxlength="255" />
            </div>
            <div class="form-group">
              <label>{{ 'SCHEDULE.LABEL_LESSON' | translate }}</label>
              <select [(ngModel)]="form.lessonId">
                <option [ngValue]="null">{{ 'COMMON.NONE' | translate }}</option>
                @for (l of options?.lessons ?? []; track l.id) {
                  <option [ngValue]="l.id">{{ l.title }} ({{ l.topic }})</option>
                }
              </select>
            </div>
            <div class="form-row">
              <div class="form-group">
                <label>{{ 'SCHEDULE.LABEL_TEACHER' | translate }}</label>
                <select [(ngModel)]="form.teacherId">
                  <option [ngValue]="null">{{ 'COMMON.NONE' | translate }}</option>
                  @for (t of options?.teachers ?? []; track t.id) {
                    <option [ngValue]="t.id">{{ t.name }}</option>
                  }
                </select>
              </div>
              <div class="form-group">
                <label>{{ 'SCHEDULE.LABEL_ROOM' | translate }}</label>
                <input [(ngModel)]="form.room" [placeholder]="'SCHEDULE.PH_ROOM' | translate" maxlength="50" />
              </div>
            </div>
            <div class="form-group">
              <label>{{ 'SCHEDULE.LABEL_NOTE' | translate }}</label>
              <textarea rows="2" [(ngModel)]="form.note"></textarea>
            </div>
            @if (formError) { <div class="error-msg">{{ formError }}</div> }
            <div class="modal-actions">
              <button class="btn-outline" (click)="showModal = false">{{ 'COMMON.CANCEL' | translate }}</button>
              <button class="btn-primary" (click)="save()" [disabled]="saving">
                {{ (saving ? 'COMMON.SAVING' : (editingId ? 'COMMON.UPDATE' : 'COMMON.CREATE')) | translate }}
              </button>
            </div>
          </div>
        </div>
      }

      <!-- Xac nhan xoa tiet -->
      @if (deleting) {
        <div class="modal-overlay" (click)="deleting = null">
          <div class="modal modal-sm" (click)="$event.stopPropagation()">
            <h2>{{ 'SCHEDULE.DELETE_SLOT' | translate }}</h2>
            <p>{{ 'SCHEDULE.DELETE_CONFIRM' | translate:{ title: deleting.title, day: (('SCHEDULE.DAY_' + deleting.dayOfWeek) | translate), start: deleting.startTime, end: deleting.endTime } }}</p>
            @if (deleteError) { <div class="error-msg">{{ deleteError }}</div> }
            <div class="modal-actions">
              <button class="btn-outline" (click)="deleting = null">{{ 'COMMON.CANCEL' | translate }}</button>
              <button class="btn-danger" (click)="doDelete()" [disabled]="saving">
                {{ (saving ? 'COMMON.DELETING' : 'COMMON.DELETE') | translate }}
              </button>
            </div>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .page-wrapper { width: 100%; max-width: var(--page-max); margin: 0 auto; padding: 40px var(--page-gutter) 60px; }
    .page-header { display: flex; align-items: center; gap: 18px; margin-bottom: 20px; }
    .header-icon { display: flex; align-items: center; justify-content: center; width: 44px; height: 44px; border-radius: 50%; background: #1E3932; color: white; flex-shrink: 0; }
    .header-text { flex: 1; }
    .page-header h1 { font-size: 1.5rem; font-weight: 700; color: #006241; margin: 0 0 4px; letter-spacing: -0.01em; }
    .page-header p { font-size: 0.9rem; color: rgba(0,0,0,0.58); margin: 0; }
    .class-chips { display: flex; gap: 8px; flex-wrap: wrap; margin-bottom: 14px; }
    .chip { display: inline-flex; align-items: center; gap: 6px; padding: 6px 16px; border: 1px solid #d6dbde; border-radius: 50px; background: white; font-size: 13px; font-weight: 600; font-family: inherit; cursor: pointer; color: rgba(0,0,0,0.70); transition: all 0.2s; }
    .chip mat-icon { font-size: 16px; width: 16px; height: 16px; }
    .chip.active { background: #00754A; color: white; border-color: #00754A; }
    .chip:hover:not(.active) { border-color: #00754A; color: #00754A; }
    .hint { display: flex; align-items: center; gap: 6px; font-size: 13px; color: rgba(0,0,0,0.58); margin: 0 0 14px; }
    .hint mat-icon { font-size: 16px; width: 16px; height: 16px; color: #00754A; flex-shrink: 0; }
    .info-box { display: flex; align-items: center; gap: 8px; margin-bottom: 16px; padding: 12px 16px; border-radius: 9px; background: #f2f0eb; color: rgba(0,0,0,0.70); font-size: 14px; }
    .info-box mat-icon { color: #00754A; }
    .error-box { display: flex; align-items: center; gap: 8px; margin-bottom: 16px; padding: 12px 16px; border-radius: 9px; background: rgba(200,32,20,0.06); color: #c82014; font-size: 14px; }
    .loading { display: flex; justify-content: center; padding: 60px 0; }
    .week-summary { font-size: 13px; font-weight: 600; color: rgba(0,0,0,0.58); margin-bottom: 10px; }
    .week-scroll { overflow-x: auto; padding-bottom: 6px; }
    .week-grid { display: grid; grid-template-columns: repeat(7, minmax(150px, 1fr)); gap: 10px; min-width: 1080px; }
    .day-col { background: white; border-radius: 12px; box-shadow: 0 0 0.5px rgba(0,0,0,0.14), 0 1px 1px rgba(0,0,0,0.24); display: flex; flex-direction: column; min-height: 220px; overflow: hidden; }
    .day-col.today { box-shadow: 0 0 0 2px #00754A; }
    .day-head { display: flex; align-items: center; justify-content: space-between; padding: 10px 12px; background: #1E3932; color: white; font-size: 13px; font-weight: 700; }
    .day-col.today .day-head { background: #00754A; }
    .day-count { min-width: 20px; padding: 1px 7px; border-radius: 50px; background: rgba(255,255,255,0.18); font-size: 11px; text-align: center; }
    .day-body { display: flex; flex-direction: column; gap: 8px; padding: 10px; flex: 1; }
    .day-empty { font-size: 12px; color: rgba(0,0,0,0.35); text-align: center; padding: 18px 0; }
    .slot { border: 1px solid #d4e9e2; border-left: 4px solid #00754A; border-radius: 8px; padding: 8px 10px; background: #f7fbf9; display: flex; flex-direction: column; gap: 4px; }
    .slot-time { display: flex; align-items: center; gap: 4px; font-size: 12px; font-weight: 700; color: #006241; }
    .slot-time mat-icon, .slot-line mat-icon { font-size: 14px; width: 14px; height: 14px; flex-shrink: 0; }
    .slot-title { font-size: 13px; font-weight: 700; color: rgba(0,0,0,0.87); line-height: 1.35; }
    .slot-line { display: flex; align-items: flex-start; gap: 4px; font-size: 12px; color: rgba(0,0,0,0.65); line-height: 1.35; }
    .slot-line mat-icon { color: #00754A; margin-top: 1px; }
    .class-line { font-weight: 700; color: #a07c3e; }
    .lesson-link { text-decoration: none; color: #00754A; font-weight: 600; }
    .lesson-link:hover span { text-decoration: underline; }
    .slot-note { font-size: 11px; color: rgba(0,0,0,0.55); font-style: italic; white-space: pre-line; }
    .slot-actions { display: flex; gap: 6px; justify-content: flex-end; margin-top: 2px; }
    .btn-icon { display: flex; align-items: center; justify-content: center; width: 26px; height: 26px; border: none; border-radius: 50%; cursor: pointer; transition: all 0.15s; }
    .btn-icon.edit { background: #d4e9e2; color: #006241; }
    .btn-icon.del { background: rgba(200,32,20,0.08); color: #c82014; }
    .btn-icon mat-icon { font-size: 15px; width: 15px; height: 15px; }
    .empty-state { text-align: center; padding: 24px; color: rgba(0,0,0,0.45); font-size: 14px; }
    .btn-primary { display: inline-flex; align-items: center; gap: 6px; padding: 9px 18px; background: #00754A; color: white; border: 1px solid #00754A; border-radius: 50px; font-size: 14px; font-weight: 600; font-family: inherit; cursor: pointer; transition: all 0.2s; white-space: nowrap; }
    .btn-primary:hover:not(:disabled) { background: #006241; border-color: #006241; }
    .btn-primary:disabled, .btn-danger:disabled { opacity: 0.55; cursor: not-allowed; }
    .btn-primary mat-icon { font-size: 18px; width: 18px; height: 18px; }
    .btn-outline { padding: 9px 18px; background: white; border: 1px solid #d6dbde; border-radius: 50px; font-size: 14px; font-weight: 600; font-family: inherit; cursor: pointer; color: rgba(0,0,0,0.87); }
    .btn-outline:hover { background: #f2f0eb; }
    .btn-danger { padding: 9px 18px; background: #c82014; color: white; border: 1px solid #c82014; border-radius: 50px; font-size: 14px; font-weight: 600; font-family: inherit; cursor: pointer; }
    .error-msg { color: #c82014; font-size: 13px; margin-bottom: 10px; white-space: pre-line; }
    .modal-overlay { position: fixed; inset: 0; background: rgba(0,0,0,0.4); display: flex; align-items: center; justify-content: center; z-index: 1000; }
    .modal { background: white; border-radius: 12px; padding: 28px 32px; width: 540px; max-width: 95vw; max-height: 90vh; overflow-y: auto; box-shadow: 0 8px 40px rgba(0,0,0,0.18); }
    .modal-sm { width: 400px; }
    .modal h2 { font-size: 1.2rem; font-weight: 700; color: #006241; margin: 0 0 18px; }
    .modal-class { font-weight: 600; color: rgba(0,0,0,0.55); font-size: 1rem; }
    .modal p { color: rgba(0,0,0,0.70); margin: 0 0 8px; }
    .form-row { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
    .form-row.three { grid-template-columns: 1.3fr 1fr 1fr; }
    .form-group { display: flex; flex-direction: column; gap: 5px; margin-bottom: 14px; min-width: 0; }
    .form-group label { font-size: 13px; font-weight: 600; color: rgba(0,0,0,0.70); }
    .form-group input, .form-group select, .form-group textarea { padding: 9px 12px; border: 1px solid #d6dbde; border-radius: 8px; font-size: 14px; font-family: inherit; outline: none; background: #f9f9f9; min-width: 0; }
    .form-group textarea { resize: vertical; }
    .form-group input:focus, .form-group select:focus, .form-group textarea:focus { border-color: #00754A; box-shadow: 0 0 0 3px rgba(0,117,74,0.10); background: white; }
    .modal-actions { display: flex; gap: 10px; justify-content: flex-end; margin-top: 16px; }
    /* Man hinh hep: xep cac ngay thanh cot doc thay vi cuon ngang */
    @media (max-width: 720px) {
      .page-wrapper { padding: 24px 16px 40px; }
      .page-header { flex-wrap: wrap; }
      .header-btn { width: 100%; justify-content: center; }
      .week-grid { grid-template-columns: 1fr; min-width: 0; }
      .day-col { min-height: 0; }
      .form-row, .form-row.three { grid-template-columns: 1fr; }
    }
  `]
})
export class ScheduleComponent implements OnInit {
  readonly days = DAYS;
  /** Thu hien tai, de to dam cot hom nay. */
  readonly today: DayOfWeek = DAYS[(new Date().getDay() + 6) % 7];

  view: ScheduleView | null = null;
  classes: ClassRoom[] = [];
  classesLoaded = false;
  slots: ClassSchedule[] = [];
  byDay: Record<DayOfWeek, ClassSchedule[]> = this.groupByDay([]);
  options: ScheduleOptions | null = null;
  loading = false;
  loadError = '';

  showModal = false;
  editingId: number | null = null;
  form: ClassScheduleRequest = this.emptyForm();
  formError = '';
  saving = false;
  deleting: ClassSchedule | null = null;
  deleteError = '';

  constructor(
    private authService: AuthService,
    private scheduleService: ScheduleService,
    private teacherService: TeacherService,
    private translate: TranslateService
  ) {}

  get currentUser() { return this.authService.getCurrentUser(); }
  get isStudent(): boolean { return this.currentUser?.role === 'STUDENT'; }
  get isTeacher(): boolean { return this.currentUser?.role === 'TEACHER'; }

  /** Chi quan ly (them / sua / xoa) khi dang xem mot lop cu the. */
  get canEdit(): boolean { return !this.isStudent && typeof this.view === 'number'; }

  get showGrid(): boolean {
    if (this.isStudent) return !!this.currentUser?.className;
    return this.view !== null;
  }

  ngOnInit(): void {
    if (this.isStudent) {
      this.loadMine();
      return;
    }
    // Giao vien: lop duoc phan cong; quan tri vien: moi lop.
    this.teacherService.getMyClasses().subscribe({
      next: list => {
        this.classes = list;
        this.classesLoaded = true;
        if (this.isTeacher) this.selectView('mine');
        else if (list.length) this.selectView(list[0].id);
      },
      error: e => {
        this.classesLoaded = true;
        this.loadError = this.errorText(e, 'SCHEDULE.ERR_LOAD');
      }
    });
  }

  selectView(view: ScheduleView): void {
    this.view = view;
    this.options = null;
    if (view === 'mine') {
      this.loadMine();
    } else {
      this.loadClass(view);
    }
  }

  private loadMine(): void {
    this.loading = true;
    this.loadError = '';
    this.scheduleService.getMySchedule().subscribe({
      next: slots => this.setSlots(slots),
      error: e => { this.loading = false; this.loadError = this.errorText(e, 'SCHEDULE.ERR_LOAD'); }
    });
  }

  private loadClass(classId: number): void {
    this.loading = true;
    this.loadError = '';
    this.scheduleService.getClassSchedule(classId).subscribe({
      next: slots => this.setSlots(slots),
      error: e => { this.loading = false; this.loadError = this.errorText(e, 'SCHEDULE.ERR_LOAD'); }
    });
    // Lua chon cho form: bai hoc da duyet cua lop, giao vien cua lop
    this.scheduleService.getOptions(classId).subscribe({
      next: o => { if (this.view === classId) this.options = o; },
      error: () => {}
    });
  }

  private setSlots(slots: ClassSchedule[]): void {
    this.slots = slots;
    this.byDay = this.groupByDay(slots);
    this.loading = false;
  }

  /** Gom tiet theo thu, trong ngay xep theo gio bat dau ("HH:mm" so sanh chuoi la du). */
  private groupByDay(slots: ClassSchedule[]): Record<DayOfWeek, ClassSchedule[]> {
    const map = Object.fromEntries(DAYS.map(d => [d, [] as ClassSchedule[]])) as Record<DayOfWeek, ClassSchedule[]>;
    for (const s of slots) map[s.dayOfWeek]?.push(s);
    for (const d of DAYS) map[d].sort((a, b) => a.startTime.localeCompare(b.startTime) || a.endTime.localeCompare(b.endTime));
    return map;
  }

  openCreate(): void {
    this.editingId = null;
    this.form = this.emptyForm();
    // Giao vien them tiet cho lop minh: mac dinh chon chinh minh lam giao vien dung lop
    const me = this.currentUser;
    if (this.isTeacher && me && this.options?.teachers.some(t => t.id === me.id)) {
      this.form.teacherId = me.id;
    }
    this.formError = '';
    this.showModal = true;
  }

  openEdit(s: ClassSchedule): void {
    this.editingId = s.id;
    this.form = {
      dayOfWeek: s.dayOfWeek,
      startTime: s.startTime,
      endTime: s.endTime,
      title: s.title,
      lessonId: s.lessonId ?? null,
      teacherId: s.teacherId ?? null,
      room: s.room ?? '',
      note: s.note ?? '',
    };
    this.formError = '';
    this.showModal = true;
  }

  save(): void {
    if (typeof this.view !== 'number') return;
    const f = this.form;
    if (!f.dayOfWeek || !f.startTime || !f.endTime || !f.title?.trim()) {
      this.formError = this.translate.instant('SCHEDULE.ERR_REQUIRED');
      return;
    }
    if (f.endTime <= f.startTime) {
      this.formError = this.translate.instant('SCHEDULE.ERR_TIME');
      return;
    }
    const classId = this.view;
    const req: ClassScheduleRequest = { ...f, title: f.title.trim() };
    this.saving = true;
    this.formError = '';
    const obs = this.editingId
      ? this.scheduleService.update(classId, this.editingId, req)
      : this.scheduleService.create(classId, req);
    obs.subscribe({
      next: () => {
        this.saving = false;
        this.showModal = false;
        this.loadClass(classId);
      },
      error: e => {
        this.saving = false;
        this.formError = this.errorText(e, 'SCHEDULE.ERR_SAVE');
      }
    });
  }

  confirmDelete(s: ClassSchedule): void {
    this.deleting = s;
    this.deleteError = '';
  }

  doDelete(): void {
    if (!this.deleting || typeof this.view !== 'number') return;
    const classId = this.view;
    this.saving = true;
    this.scheduleService.delete(classId, this.deleting.id).subscribe({
      next: () => {
        this.saving = false;
        this.deleting = null;
        this.loadClass(classId);
      },
      error: e => {
        this.saving = false;
        this.deleteError = this.errorText(e, 'SCHEDULE.ERR_SAVE');
      }
    });
  }

  private emptyForm(): ClassScheduleRequest {
    return { dayOfWeek: 'MONDAY', startTime: '07:00', endTime: '07:45', title: '', lessonId: null, teacherId: null, room: '', note: '' };
  }

  /**
   * Backend tra loi dang { error: "..." }; loi kiem tra du lieu (@Valid) dang
   * { error: "Validation failed", details: { truong: "thong bao" } } -> hien cac thong bao chi tiet.
   */
  private errorText(e: any, fallbackKey: string): string {
    const details = e?.error?.details;
    if (details && typeof details === 'object') {
      const msgs = Object.values(details).filter(Boolean);
      if (msgs.length) return msgs.join('\n');
    }
    return e?.error?.error || this.translate.instant(fallbackKey);
  }
}
