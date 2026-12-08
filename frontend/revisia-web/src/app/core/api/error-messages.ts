/**
 * The services answer errors in English (the API language). The screens are in French, so the messages a user
 * can really see are translated here, in one place. Unknown messages are shown as they are.
 */
const FRENCH: Record<string, string> = {
  'Quiz not found': 'Quiz introuvable.',
  'Question not found': 'Question introuvable.',
  'Attempt not found': 'Tentative introuvable.',
  'Not authenticated': 'Session expirée, reconnectez-vous.',
  'This quiz belongs to another teacher': "Ce quiz appartient à un autre enseignant.",
  'This course does not belong to you': "Ce cours ne vous appartient pas.",
  'A quiz without questions cannot be published': 'Un quiz sans question ne peut pas être publié.',
  'Quiz service unavailable': 'Service indisponible, réessayez dans un instant.',
};

export function toFrench(message: string): string {
  return FRENCH[message] ?? message;
}
