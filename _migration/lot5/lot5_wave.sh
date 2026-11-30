#!/bin/bash
# Outil d'étapes du Lot 5 — SÛR PAR DÉFAUT.
#   ./lot5_wave.sh backup <n>   : crée _backups/lot5_etape<n>_<date>.zip (aucune modification du projet) — TOUJOURS avant une étape
#   ./lot5_wave.sh list <n>     : affiche les fichiers que l'étape <n> supprimerait (aucune modification)
#   ./lot5_wave.sh delete <n>   : supprime les fichiers de l'étape <n>. EXIGE  LOT5_CONFIRM=OUI_J_AI_L_ACCORD_ETAPE_<n>  ET un backup < 1 h
# Rien n'est supprimé sans ces deux conditions. Restauration : décompresser le backup à la racine du dépôt.
set -euo pipefail
cd "$(dirname "$0")/../.."
P=app/src/main/java/com/campusconnect/app
step_files() {
  case "$1" in
    2) ls $P/ui/{AdminScreen,AnnouncementsScreen,AssistantScreen,AuthScreen,ChatScreen,ConversationScreen,ConversationsScreen,EventDetailScreen,EventParticipantsScreen,EventScannerScreen,EventsScreen,HomeScreen,JobDetailScreen,JobsScreen,NotificationsScreen,RidesScreen,ScheduleScreen}.kt $P/ui/theme/Theme.kt ;;
    3) ls $P/ui/{EventUi,ScheduleDialogs,StateViews}.kt $P/ui/components/EmsiLogo.kt $P/ui/theme/{Shape,Type}.kt ;;
    4) ls $P/data/KotlinBridge.kt $P/ui/ChatComponents.kt $P/ui/theme/Color.kt $P/ui/ProfileScreen.kt ;;
    *) echo "étape inconnue (2, 3 ou 4 pour des suppressions de fichiers ; 5 = Gradle, voir PLAN_LOT5.md)" >&2; exit 2 ;;
  esac
}
cmd=${1:-}; n=${2:-}
case "$cmd" in
  backup) mkdir -p _backups; f="_backups/lot5_etape${n}_$(date +%Y%m%d_%H%M%S).zip"
          zip -qr "$f" . -x '_backups/*' -x '*/build/*' -x '*/node_modules/*' -x '.gradle/*'; echo "backup créé : $f ($(du -h "$f" | cut -f1))" ;;
  list)   step_files "$n" ;;
  delete) [ "${LOT5_CONFIRM:-}" = "OUI_J_AI_L_ACCORD_ETAPE_${n}" ] || { echo "REFUS : confirmation explicite manquante (LOT5_CONFIRM)." >&2; exit 3; }
          last=$(ls -t _backups/lot5_etape${n}_*.zip 2>/dev/null | head -1 || true)
          [ -n "$last" ] && [ $(( $(date +%s) - $(stat -c %Y "$last") )) -lt 3600 ] || { echo "REFUS : pas de backup de l'étape ${n} datant de moins d'1 h." >&2; exit 4; }
          step_files "$n" | xargs -r rm -v ;;
  *) sed -n 2,7p "$0"; exit 1 ;;
esac
