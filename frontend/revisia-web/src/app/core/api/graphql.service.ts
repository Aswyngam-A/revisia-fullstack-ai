import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { API_URL } from './api-url';
import { toFrench } from './error-messages';

interface GraphQlResponse<T> {
  data: T | null;
  errors?: { message: string }[];
}

/** GraphQL is just an HTTP POST with { query, variables }: no extra library needed. */
@Injectable({ providedIn: 'root' })
export class GraphqlService {
  private http = inject(HttpClient);

  /** @param path the GraphQL endpoint of a service, for example '/api/quizzes/graphql' */
  request<T>(path: string, query: string, variables: Record<string, unknown> = {}): Observable<T> {
    return this.http.post<GraphQlResponse<T>>(`${API_URL}${path}`, { query, variables }).pipe(
      map((res) => {
        // GraphQL answers HTTP 200 even on error: the errors are in the body
        if (res.errors?.length) throw new Error(toFrench(res.errors[0].message));
        return res.data as T;
      }),
    );
  }
}
