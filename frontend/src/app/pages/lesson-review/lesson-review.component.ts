import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSnackBar } from '@angular/material/snack-bar';
import { TranslateModule, TranslateService } from '@ngx-translate/core';
import { LessonService } from '../../services/lesson.service';
import { Lesson, LessonStatus } from '../../models/models';

/**
 * Kiem duyet bai hoc (chi CHECKER va ADMIN): xem bai theo trang thai, xem truoc noi dung,
 * duyet hoac tu choi (bat buoc nhap ly do). Chi duyet / tu choi duoc bai dang cho duyet.
 */
@Component({
  selector: 'app-lesson-review',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, MatIconModule, MatProgressSpinnerModule, TranslateModule],
  template: `
    <div class="page-wrapper">
      <div class="page-header">
        <div class="header-icon"><mat-icon>fact_check</mat-icon></div>
        <div>
          <h1>{{ 'LESSON_REVIEW.TITLE' | translate }}</h1>
          <p>{{ 'LESSON_REVIEW.SUBTITLE' | translate }}</p>
        </div>
      </div>

      <div class="tabs">
        @for (t of tabs; track t.status) {
          <button class="tab" [class.active]="status === t.status" (click)="switchTab(t.status)">
            <mat-icon>{{ t.icon }}</mat-icon> {{ t.label | translate }}
            <span class="tab-count" [class]="'count-' + t.status.toLowerCase()">{{ counts[t.status] ?? 0 }}</span>
          </button>
        }
      </div>

      @if (loadError) {
        <div class="error-box"><mat-icon>error_outline</mat-icon> {{ loadError }}</div>
      }

      @if (loading) {
        <div class="loading"><mat-spinner diameter="40"></mat-spinner></div>
      } @else {
        <div class="layout">
          <aside class="lesson-list">
            @for (l of lessons; track l.id) {
              <button class="lesson-card" [class.active]="selected?.id === l.id" (click)="select(l)">
                <div class="card-top">
                  <span class="lesson-title">{{ l.title }}</span>
                  <span class="difficulty-badge" [class]="'diff-' + l.difficulty.toLowerCase()">{{ ('COMMON.' + l.difficulty) | translate }}</span>
                </div>
                <span class="topic-badge">{{ l.topic }}</span>
                <div class="card-meta">
                  <span><mat-icon>person</mat-icon>{{ l.createdByName || ('LESSON_REVIEW.UNKNOWN' | translate) }}</span>
                  @if (status === 'PENDING') {
                    <span><mat-icon>schedule</mat-icon>{{ l.submittedAt | date:'dd/MM/yyyy HH:mm' }}</span>
                  } @else {
                    <span><mat-icon>how_to_reg</mat-icon>{{ l.reviewedAt | date:'dd/MM/yyyy HH:mm' }}</span>
                  }
                </div>
              </button>
            }
            @if (lessons.length === 0) {
              <div class="empty-state">
                <mat-icon>inbox</mat-icon>
                {{ (status === 'PENDING' ? 'LESSON_REVIEW.EMPTY_PENDING' : 'LESSON_REVIEW.EMPTY') | translate }}
              </div>
            }
          </aside>

          <section class="detail">
            @if (!selected) {
              <div class="placeholder">
                <mat-icon>preview</mat-icon>
                <p>{{ 'LESSON_REVIEW.SELECT_HINT' | translate }}</p>
              </div>
            } @else {
              <div class="detail-header">
                <div class="detail-title">
                  <h2>{{ selected.title }}</h2>
                  <div class="meta-row">
                    <span class="status-badge" [class]="'status-' + (selected.status || 'APPROVED').toLowerCase()">
                      {{ ('LESSONS.STATUS_' + (selected.status || 'APPROVED')) | translate }}
                    </span>
                    <span class="topic-badge">{{ selected.topic }}</span>
                    <span class="difficulty-badge" [class]="'diff-' + selected.difficulty.toLowerCase()">{{ ('COMMON.' + selected.difficulty) | translate }}</span>
                  </div>
                </div>
                <a class="btn-outline open-link" [routerLink]="['/lessons', selected.id]">
                  <mat-icon>open_in_new</mat-icon> {{ 'LESSON_REVIEW.OPEN_LESSON' | translate }}
                </a>
              </div>

              <dl class="info-grid">
                <dt>{{ 'LESSON_REVIEW.CREATED_BY' | translate }}</dt>
                <dd>{{ selected.createdByName || ('LESSON_REVIEW.UNKNOWN' | translate) }}</dd>
                <dt>{{ 'LESSON_REVIEW.SUBMITTED_AT' | translate }}</dt>
                <dd>{{ (selected.submittedAt | date:'dd/MM/yyyy HH:mm') || '—' }}</dd>
                @if (selected.molecule) {
                  <dt>{{ 'LESSON_REVIEW.MOLECULE' | translate }}</dt>
                  <dd>{{ selected.molecule.name }} ({{ selected.molecule.formula }})</dd>
                }
                @if (selected.status !== 'PENDING' && selected.reviewedByName) {
                  <dt>{{ 'LESSON_REVIEW.REVIEWED_BY' | translate }}</dt>
                  <dd>{{ selected.reviewedByName }}</dd>
                  <dt>{{ 'LESSON_REVIEW.REVIEWED_AT' | translate }}</dt>
                  <dd>{{ selected.reviewedAt | date:'dd/MM/yyyy HH:mm' }}</dd>
                }
              </dl>

              @if (selected.status === 'REJECTED' && selected.reviewNote) {
                <div class="reject-box">
                  <strong><mat-icon>feedback</mat-icon> {{ 'LESSON_REVIEW.REJECT_REASON' | translate }}</strong>
                  <p>{{ selected.reviewNote }}</p>
                </div>
              }

              @if (selected.status === 'PENDING') {
                <div class="action-bar">
                  <button class="btn-primary" (click)="approve()" [disabled]="acting">
                    <mat-icon>check_circle</mat-icon> {{ 'LESSON_REVIEW.APPROVE' | translate }}
                  </button>
                  <button class="btn-danger" (click)="openReject()" [disabled]="acting">
                    <mat-icon>block</mat-icon> {{ 'LESSON_REVIEW.REJECT' | translate }}
                  </button>
                </div>
              }
              @if (actionError) { <div class="error-msg">{{ actionError }}</div> }

              <p class="preview-note"><mat-icon>visibility</mat-icon> {{ 'LESSON_REVIEW.PREVIEW_NOTE' | translate }}</p>
              <!-- Noi dung CHUA duoc duyet: dung [innerHTML] voi bo loc mac dinh cua Angular
                   (khong bypassSecurityTrustHtml) de chan script/thuoc tinh nguy hiem khi xem truoc. -->
              @if (selected.content) {
                <div class="content-html" [innerHTML]="selected.content"></div>
              } @else {
                <div class="empty-state">{{ 'LESSON_REVIEW.NO_CONTENT' | translate }}</div>
              }
            }
          </section>
        </div>
      }

      <!-- Tu choi: bat buoc nhap ly do -->
      @if (rejecting && selected) {
        <div class="modal-overlay" (click)="rejecting = false">
          <div class="modal" (click)="$event.stopPropagation()">
            <h2>{{ 'LESSON_REVIEW.REJECT_TITLE' | translate }}</h2>
            <p class="modal-lesson">{{ selected.title }}</p>
            <div class="form-group">
              <label>{{ 'LESSON_REVIEW.REJECT_PROMPT' | translate }}</label>
              <textarea rows="5" [(ngModel)]="rejectNote" [placeholder]="'LESSON_REVIEW.REJECT_PH' | translate"></textarea>
            </div>
            @if (rejectError) { <div class="error-msg">{{ rejectError }}</div> }
            <div class="modal-actions">
              <button class="btn-outline" (click)="rejecting = false">{{ 'COMMON.CANCEL' | translate }}</button>
              <button class="btn-danger" (click)="confirmReject()" [disabled]="acting">
                <mat-icon>block</mat-icon> {{ 'LESSON_REVIEW.REJECT' | translate }}
              </button>
            </div>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .page-wrapper { width: 100%; max-width: var(--page-max); margin: 0 auto; padding: 40px var(--page-gutter) 60px; }
    .page-header { display: flex; align-items: center; gap: 18px; margin-bottom: 24px; }
    .header-icon { display: flex; align-items: center; justify-content: center; width: 44px; height: 44px; border-radius: 50%; background: #1E3932; color: white; flex-shrink: 0; }
    .page-header h1 { font-size: 1.5rem; font-weight: 700; color: #006241; margin: 0 0 4px; letter-spacing: -0.01em; }
    .page-header p { font-size: 0.9rem; color: rgba(0,0,0,0.58); margin: 0; }
    .tabs { display: flex; gap: 6px; border-bottom: 1px solid #edebe9; margin-bottom: 20px; flex-wrap: wrap; }
    .tab { display: inline-flex; align-items: center; gap: 6px; padding: 10px 14px; border: none; background: transparent; font-family: inherit; font-size: 14px; font-weight: 600; color: rgba(0,0,0,0.58); cursor: pointer; border-bottom: 2px solid transparent; margin-bottom: -1px; }
    .tab mat-icon { font-size: 18px; width: 18px; height: 18px; }
    .tab.active { color: #006241; border-bottom-color: #00754A; }
    .tab-count { min-width: 20px; padding: 1px 7px; border-radius: 50px; font-size: 11px; font-weight: 700; background: #edebe9; color: rgba(0,0,0,0.70); }
    .count-pending { background: #faf6ee; color: #a07c3e; }
    .count-approved { background: #d4e9e2; color: #006241; }
    .count-rejected { background: rgba(200,32,20,0.08); color: #c82014; }
    .loading { display: flex; justify-content: center; padding: 60px 0; }
    .layout { display: grid; grid-template-columns: 340px 1fr; gap: 24px; align-items: start; }
    .lesson-list { display: flex; flex-direction: column; gap: 10px; }
    .lesson-card { text-align: left; background: white; border: 1px solid transparent; border-radius: 12px; padding: 14px 16px; cursor: pointer; font-family: inherit; box-shadow: 0 0 0.5px rgba(0,0,0,0.14), 0 1px 1px rgba(0,0,0,0.24); transition: all 0.2s; display: flex; flex-direction: column; gap: 8px; align-items: flex-start; }
    .lesson-card:hover { border-color: #00754A; }
    .lesson-card.active { border-color: #00754A; background: #f2f8f5; box-shadow: 0 0 0 3px rgba(0,117,74,0.12); }
    .card-top { display: flex; align-items: flex-start; justify-content: space-between; gap: 8px; width: 100%; }
    .lesson-title { font-size: 0.95rem; font-weight: 700; color: rgba(0,0,0,0.87); }
    .card-meta { display: flex; flex-wrap: wrap; gap: 12px; font-size: 12px; color: rgba(0,0,0,0.58); }
    .card-meta span { display: inline-flex; align-items: center; gap: 4px; }
    .card-meta mat-icon { font-size: 15px; width: 15px; height: 15px; color: #00754A; }
    .topic-badge { display: inline-block; padding: 3px 10px; font-size: 12px; font-weight: 600; color: #00754A; background: #d4e9e2; border-radius: 50px; }
    .difficulty-badge { font-size: 11px; font-weight: 600; padding: 3px 10px; border-radius: 50px; white-space: nowrap; }
    .diff-easy { background: #d4e9e2; color: #006241; }
    .diff-medium { background: #faf6ee; color: #a07c3e; }
    .diff-hard { background: rgba(200,32,20,0.08); color: #c82014; }
    .status-badge { font-size: 11px; font-weight: 700; padding: 3px 10px; border-radius: 50px; text-transform: uppercase; letter-spacing: 0.02em; }
    .status-pending { background: #faf6ee; color: #a07c3e; }
    .status-approved { background: #d4e9e2; color: #006241; }
    .status-rejected { background: rgba(200,32,20,0.08); color: #c82014; }
    .detail { background: white; border-radius: 12px; padding: 24px 28px; box-shadow: 0 0 0.5px rgba(0,0,0,0.14), 0 1px 1px rgba(0,0,0,0.24); min-height: 320px; }
    .placeholder { display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 8px; padding: 80px 20px; color: rgba(0,0,0,0.45); text-align: center; }
    .placeholder mat-icon { font-size: 40px; width: 40px; height: 40px; color: #00754A; }
    .detail-header { display: flex; justify-content: space-between; align-items: flex-start; gap: 16px; margin-bottom: 16px; }
    .detail-title h2 { margin: 0 0 10px; font-size: 1.35rem; color: rgba(0,0,0,0.87); line-height: 1.35; }
    .meta-row { display: flex; gap: 8px; flex-wrap: wrap; align-items: center; }
    .info-grid { display: grid; grid-template-columns: max-content 1fr; gap: 6px 16px; margin: 0 0 16px; font-size: 14px; }
    .info-grid dt { color: rgba(0,0,0,0.58); font-weight: 600; }
    .info-grid dd { margin: 0; color: rgba(0,0,0,0.87); }
    .reject-box { padding: 12px 16px; border-radius: 9px; background: rgba(200,32,20,0.06); color: #c82014; margin-bottom: 16px; }
    .reject-box strong { display: flex; align-items: center; gap: 6px; font-size: 13px; }
    .reject-box strong mat-icon { font-size: 18px; width: 18px; height: 18px; }
    .reject-box p { margin: 6px 0 0; color: rgba(0,0,0,0.80); font-size: 14px; white-space: pre-line; }
    .action-bar { display: flex; gap: 10px; margin-bottom: 12px; flex-wrap: wrap; }
    .preview-note { display: flex; align-items: center; gap: 6px; font-size: 13px; color: rgba(0,0,0,0.58); margin: 16px 0 8px; padding-top: 16px; border-top: 1px solid #edebe9; }
    .preview-note mat-icon { font-size: 16px; width: 16px; height: 16px; color: #00754A; }
    .content-html { line-height: 1.85; font-size: 15px; color: rgba(0,0,0,0.87); }
    .content-html ::ng-deep h2 { color: #006241; font-weight: 700; margin-top: 24px; }
    .content-html ::ng-deep h3 { font-weight: 700; margin-top: 18px; }
    .content-html ::ng-deep ul { padding-left: 20px; }
    .content-html ::ng-deep table { width: 100%; border-collapse: collapse; margin: 16px 0; font-size: 14px; display: block; overflow-x: auto; }
    .content-html ::ng-deep th, .content-html ::ng-deep td { border: 1px solid #edebe9; padding: 9px 12px; text-align: left; }
    .content-html ::ng-deep th { background: #f7f6f5; }
    .empty-state { display: flex; flex-direction: column; align-items: center; gap: 6px; text-align: center; padding: 32px; color: rgba(0,0,0,0.45); font-size: 14px; }
    .empty-state mat-icon { color: #00754A; }
    .btn-primary { display: inline-flex; align-items: center; gap: 6px; padding: 9px 18px; background: #00754A; color: white; border: 1px solid #00754A; border-radius: 50px; font-size: 14px; font-weight: 600; font-family: inherit; cursor: pointer; transition: all 0.2s; }
    .btn-primary:hover:not(:disabled) { background: #006241; border-color: #006241; }
    .btn-primary:disabled, .btn-danger:disabled { opacity: 0.55; cursor: not-allowed; }
    .btn-primary mat-icon, .btn-danger mat-icon, .btn-outline mat-icon { font-size: 18px; width: 18px; height: 18px; }
    .btn-danger { display: inline-flex; align-items: center; gap: 6px; padding: 9px 18px; background: #c82014; color: white; border: 1px solid #c82014; border-radius: 50px; font-size: 14px; font-weight: 600; font-family: inherit; cursor: pointer; }
    .btn-danger:hover:not(:disabled) { background: #a5180e; border-color: #a5180e; }
    .btn-outline { display: inline-flex; align-items: center; gap: 6px; padding: 8px 16px; background: white; border: 1px solid #d6dbde; border-radius: 50px; font-size: 13px; font-weight: 600; font-family: inherit; cursor: pointer; color: rgba(0,0,0,0.87); text-decoration: none; white-space: nowrap; }
    .btn-outline:hover { background: #f2f0eb; }
    .error-msg { color: #c82014; font-size: 13px; margin-bottom: 10px; }
    .error-box { display: flex; align-items: center; gap: 8px; margin-bottom: 16px; padding: 12px 16px; border-radius: 9px; background: rgba(200,32,20,0.06); color: #c82014; font-size: 14px; }
    .modal-overlay { position: fixed; inset: 0; background: rgba(0,0,0,0.4); display: flex; align-items: center; justify-content: center; z-index: 1000; }
    .modal { background: white; border-radius: 12px; padding: 32px; width: 480px; max-width: 95vw; box-shadow: 0 8px 40px rgba(0,0,0,0.18); }
    .modal h2 { font-size: 1.2rem; font-weight: 700; color: #c82014; margin: 0 0 6px; }
    .modal-lesson { margin: 0 0 16px; font-weight: 600; color: rgba(0,0,0,0.70); }
    .form-group { display: flex; flex-direction: column; gap: 6px; margin-bottom: 12px; }
    .form-group label { font-size: 13px; font-weight: 600; color: rgba(0,0,0,0.70); }
    .form-group textarea { padding: 9px 13px; border: 1px solid #d6dbde; border-radius: 8px; font-size: 14px; font-family: inherit; outline: none; background: #f9f9f9; resize: vertical; }
    .form-group textarea:focus { border-color: #00754A; box-shadow: 0 0 0 3px rgba(0,117,74,0.10); background: white; }
    .modal-actions { display: flex; gap: 10px; justify-content: flex-end; margin-top: 16px; }
    @media (max-width: 900px) { .layout { grid-template-columns: 1fr; } .detail-header { flex-direction: column; } }
    @media (max-width: 640px) { .page-wrapper { padding: 24px 16px 40px; } .detail { padding: 20px 16px; } }
  `]
})
export class LessonReviewComponent implements OnInit {
  tabs: { status: LessonStatus; icon: string; label: string }[] = [
    { status: 'PENDING', icon: 'hourglass_top', label: 'LESSON_REVIEW.TAB_PENDING' },
    { status: 'APPROVED', icon: 'verified', label: 'LESSON_REVIEW.TAB_APPROVED' },
    { status: 'REJECTED', icon: 'block', label: 'LESSON_REVIEW.TAB_REJECTED' },
  ];
  status: LessonStatus = 'PENDING';
  counts: Partial<Record<LessonStatus, number>> = {};
  lessons: Lesson[] = [];
  selected: Lesson | null = null;
  loading = false;
  loadError = '';
  acting = false;
  actionError = '';

  rejecting = false;
  rejectNote = '';
  rejectError = '';

  constructor(
    private lessonService: LessonService,
    private snackBar: MatSnackBar,
    private translate: TranslateService
  ) {}

  ngOnInit(): void {
    this.load();
  }

  switchTab(status: LessonStatus): void {
    if (this.status === status) return;
    this.status = status;
    this.selected = null;
    this.load();
  }

  /**
   * Tai danh sach theo tab hien tai va so luong cua tung tab, chon san bai dau tien.
   * Sau khi duyet / tu choi, bai vua xu ly roi khoi tab "Cho duyet" nen bai ke tiep duoc chon.
   */
  load(): void {
    this.loading = true;
    this.loadError = '';
    this.lessonService.getReviewCounts().subscribe({ next: c => this.counts = c, error: () => {} });
    this.lessonService.getForReview(this.status).subscribe({
      next: list => {
        this.lessons = list;
        this.loading = false;
        this.selected = list.length ? list[0] : null;
      },
      error: e => {
        this.loading = false;
        this.loadError = this.errorText(e, 'LESSON_REVIEW.ERR_LOAD');
      }
    });
  }

  select(lesson: Lesson): void {
    this.selected = lesson;
    this.actionError = '';
  }

  approve(): void {
    if (!this.selected) return;
    const lesson = this.selected;
    this.acting = true;
    this.actionError = '';
    this.lessonService.approve(lesson.id).subscribe({
      next: () => {
        this.acting = false;
        this.notify('LESSON_REVIEW.APPROVED_MSG', lesson.title);
        this.load();
      },
      error: e => {
        this.acting = false;
        this.actionError = this.errorText(e, 'LESSON_REVIEW.ERR_ACTION');
      }
    });
  }

  openReject(): void {
    this.rejectNote = '';
    this.rejectError = '';
    this.rejecting = true;
  }

  confirmReject(): void {
    if (!this.selected) return;
    const note = this.rejectNote.trim();
    if (!note) {
      this.rejectError = this.translate.instant('LESSON_REVIEW.ERR_REASON');
      return;
    }
    const lesson = this.selected;
    this.acting = true;
    this.rejectError = '';
    this.lessonService.reject(lesson.id, note).subscribe({
      next: () => {
        this.acting = false;
        this.rejecting = false;
        this.notify('LESSON_REVIEW.REJECTED_MSG', lesson.title);
        this.load();
      },
      error: e => {
        this.acting = false;
        this.rejectError = this.errorText(e, 'LESSON_REVIEW.ERR_ACTION');
      }
    });
  }

  private notify(key: string, title: string): void {
    this.snackBar.open(
      this.translate.instant(key, { title }),
      this.translate.instant('COMMON.CLOSE'),
      { duration: 3000 }
    );
  }

  /** Backend tra loi dang { error: "..." }. */
  private errorText(e: any, fallbackKey: string): string {
    return e?.error?.error || this.translate.instant(fallbackKey);
  }
}
