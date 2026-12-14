import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { ClassSchedule, ClassScheduleRequest, ScheduleOptions } from '../models/models';
import { environment } from '../../environments/environment';

/**
 * Thoi khoa bieu cua lop. Hoc sinh chi xem lop minh; giao vien quan ly lop duoc phan cong;
 * quan tri vien quan ly moi lop (backend kiem tra quyen theo lop).
 */
@Injectable({ providedIn: 'root' })
export class ScheduleService {
  private apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  /** Hoc sinh: lop cua minh; giao vien: cac lop duoc phan cong; quan tri vien: moi lop. */
  getMySchedule(): Observable<ClassSchedule[]> {
    return this.http.get<ClassSchedule[]>(`${this.apiUrl}/schedule/my`);
  }

  getClassSchedule(classId: number): Observable<ClassSchedule[]> {
    return this.http.get<ClassSchedule[]>(`${this.apiUrl}/classes/${classId}/schedule`);
  }

  getOptions(classId: number): Observable<ScheduleOptions> {
    return this.http.get<ScheduleOptions>(`${this.apiUrl}/classes/${classId}/schedule/options`);
  }

  create(classId: number, request: ClassScheduleRequest): Observable<ClassSchedule> {
    return this.http.post<ClassSchedule>(`${this.apiUrl}/classes/${classId}/schedule`, request);
  }

  update(classId: number, id: number, request: ClassScheduleRequest): Observable<ClassSchedule> {
    return this.http.put<ClassSchedule>(`${this.apiUrl}/classes/${classId}/schedule/${id}`, request);
  }

  delete(classId: number, id: number): Observable<any> {
    return this.http.delete(`${this.apiUrl}/classes/${classId}/schedule/${id}`);
  }
}
