export type QuizStatus = 'GENERATING' | 'DRAFT' | 'PUBLISHED' | 'FAILED';

/** French label of each status, shown to the teacher. */
export const STATUS_LABELS: Record<QuizStatus, string> = {
  GENERATING: 'En génération',
  DRAFT: 'Brouillon',
  PUBLISHED: 'Publié',
  FAILED: 'Échec',
};

export const DIFFICULTY_LABELS: Record<string, string> = {
  EASY: 'Facile',
  MEDIUM: 'Moyen',
  HARD: 'Difficile',
};
