package dev.bentianjia.globalreplay.i18n;

import dev.bentianjia.globalreplay.config.ReplayConfig;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

public final class Messages {
    private static final Map<Language, Map<Key, String>> TRANSLATIONS = new EnumMap<>(Language.class);

    static {
        Map<Key, String> en = new EnumMap<>(Key.class);
        en.put(Key.NOT_IN_REPLAY, "&cYou are not in a replay world.");
        en.put(Key.USAGE_ENTER, "&cUsage: /replay enter <dimension> <yyyy-MM-dd_HH:mm> [player|uuid|me]");
        en.put(Key.TIME_FORMAT_ENTER, "&cTime format must be yyyy-MM-dd_HH:mm, for example 2024-01-15_23:00");
        en.put(Key.USAGE_SPEED, "&cUsage: /replay speed <0.5/1/2/4>");
        en.put(Key.SPEED_VALUES, "&cPlayback speed must be 0.5, 1, 2, or 4.");
        en.put(Key.USAGE_GOTO, "&cUsage: /replay goto <yyyy-MM-dd_HH:mm>");
        en.put(Key.TIME_FORMAT_GOTO, "&cTime format must be yyyy-MM-dd_HH:mm, for example 2024-01-15_23:47");
        en.put(Key.USAGE_FOCUS, "&cUsage: /replay focus <player|uuid|me>");
        en.put(Key.PLAYER_NOT_FOUND, "&cPlayer not found in the current replay yet: &f{0}");
        en.put(Key.NO_LOADED_DIMENSIONS, "&7No loaded dimensions found.");
        en.put(Key.LIST_FAILED, "&cFailed to read replay list.");
        en.put(Key.NO_RELOAD_PERMISSION, "&cYou do not have permission to reload GlobalReplay.");
        en.put(Key.CONFIG_RELOADED, "&aConfiguration reloaded.");
        en.put(Key.NO_REPLAY_FILES, "&7{0}: no replay files found.");
        en.put(Key.SHARD_HEADER, "&b{0}&7: one file = 60 minutes");
        en.put(Key.PLAYER_ONLY, "&cThis command can only be run by a player.");
        en.put(Key.HELP_TITLE, "&bGlobalReplay commands");
        en.put(Key.HELP_ENTER, "&7/replay enter <dimension> <yyyy-MM-dd_HH:mm> [player|uuid|me]");
        en.put(Key.HELP_PAUSE, "&7/replay pause");
        en.put(Key.HELP_SPEED, "&7/replay speed <0.5/1/2/4>");
        en.put(Key.HELP_GOTO, "&7/replay goto <yyyy-MM-dd_HH:mm>");
        en.put(Key.HELP_FOCUS, "&7/replay focus <player|uuid|me>");
        en.put(Key.HELP_EXIT, "&7/replay exit");
        en.put(Key.HELP_LIST, "&7/replay list [dimension]");
        en.put(Key.HELP_RELOAD, "&7/replay reload");
        en.put(Key.REPLAY_PAUSED, "&eReplay paused.");
        en.put(Key.REPLAY_RESUMED, "&aReplay resumed.");
        en.put(Key.SPEED_SET, "&aPlayback speed set to &f{0}x");
        en.put(Key.JUMPED, "&aJumped to &f{0}");
        en.put(Key.PLAYER_DIED, "Player died");
        en.put(Key.FOCUSED_PLAYER, "&aFocused replay player &f{0}");
        en.put(Key.SERVER_OFFLINE, "&7Server was offline for {0} minutes");
        en.put(Key.NO_ENTER_PERMISSION, "&cYou do not have permission to enter replay worlds.");
        en.put(Key.ALREADY_IN_REPLAY, "&cYou are already in a replay world.");
        en.put(Key.DECOMPRESSING, "&eDecompressing replay files, please wait...");
        en.put(Key.READ_FAILED, "&cFailed to read replay file.");
        en.put(Key.EXITED_CACHE, "&aExited replay world. Temporary decompressed cache will be deleted after 5 idle minutes.");
        en.put(Key.DECOMPLETE, "&aDecompression complete, loading parallel world...");
        en.put(Key.UNKNOWN_DIMENSION, "&cUnknown dimension or world: &f{0}");
        en.put(Key.WORLD_CREATE_FAILED, "&cFailed to create parallel world.");
        en.put(Key.ENTERED_WORLD, "&aEntered parallel world &f{0}&a, &f{1}&a players loaded{2}");
        en.put(Key.FOCUS_SUFFIX, "&7, focusing &f{0}");
        TRANSLATIONS.put(Language.EN, en);

        Map<Key, String> zh = copy(en);
        zh.put(Key.NOT_IN_REPLAY, "&c你不在回放世界中。");
        zh.put(Key.USAGE_ENTER, "&c用法：/replay enter <维度> <yyyy-MM-dd_HH:mm> [玩家名|UUID|me]");
        zh.put(Key.TIME_FORMAT_ENTER, "&c时间格式必须为 yyyy-MM-dd_HH:mm，例如 2024-01-15_23:00");
        zh.put(Key.USAGE_SPEED, "&c用法：/replay speed <0.5/1/2/4>");
        zh.put(Key.SPEED_VALUES, "&c播放速度只能是 0.5、1、2 或 4。");
        zh.put(Key.USAGE_GOTO, "&c用法：/replay goto <yyyy-MM-dd_HH:mm>");
        zh.put(Key.TIME_FORMAT_GOTO, "&c时间格式必须为 yyyy-MM-dd_HH:mm，例如 2024-01-15_23:47");
        zh.put(Key.USAGE_FOCUS, "&c用法：/replay focus <玩家名|UUID|me>");
        zh.put(Key.PLAYER_NOT_FOUND, "&c当前回放中还没有找到玩家：&f{0}");
        zh.put(Key.NO_LOADED_DIMENSIONS, "&7没有找到已加载的维度。");
        zh.put(Key.LIST_FAILED, "&c读取回放列表失败。");
        zh.put(Key.NO_RELOAD_PERMISSION, "&c你没有权限重载 GlobalReplay。");
        zh.put(Key.CONFIG_RELOADED, "&a配置已重载。");
        zh.put(Key.NO_REPLAY_FILES, "&7{0}：暂无回放文件。");
        zh.put(Key.SHARD_HEADER, "&b{0}&7：一个文件 = 60 分钟");
        zh.put(Key.PLAYER_ONLY, "&c该命令只能由玩家执行。");
        zh.put(Key.HELP_TITLE, "&bGlobalReplay 命令");
        zh.put(Key.HELP_ENTER, "&7/replay enter <维度> <yyyy-MM-dd_HH:mm> [玩家名|UUID|me]");
        zh.put(Key.HELP_FOCUS, "&7/replay focus <玩家名|UUID|me>");
        zh.put(Key.HELP_LIST, "&7/replay list [维度]");
        zh.put(Key.REPLAY_PAUSED, "&e回放已暂停。");
        zh.put(Key.REPLAY_RESUMED, "&a回放已继续。");
        zh.put(Key.SPEED_SET, "&a播放速度已设置为 &f{0}x");
        zh.put(Key.JUMPED, "&a已跳转到 &f{0}");
        zh.put(Key.PLAYER_DIED, "玩家死亡");
        zh.put(Key.FOCUSED_PLAYER, "&a已跟踪回放玩家 &f{0}");
        zh.put(Key.SERVER_OFFLINE, "&7服务器离线 {0} 分钟");
        zh.put(Key.NO_ENTER_PERMISSION, "&c你没有权限进入回放世界。");
        zh.put(Key.ALREADY_IN_REPLAY, "&c你已经在回放世界中。");
        zh.put(Key.DECOMPRESSING, "&e正在解压回放文件，请稍候...");
        zh.put(Key.READ_FAILED, "&c回放文件读取失败。");
        zh.put(Key.EXITED_CACHE, "&a已退出回放世界。临时解压缓存会在空闲 5 分钟后删除。");
        zh.put(Key.DECOMPLETE, "&a解压完成，正在加载平行世界...");
        zh.put(Key.UNKNOWN_DIMENSION, "&c找不到维度或世界：&f{0}");
        zh.put(Key.WORLD_CREATE_FAILED, "&c平行世界创建失败。");
        zh.put(Key.ENTERED_WORLD, "&a已进入平行世界 &f{0}&a，共 &f{1}&a 名玩家{2}");
        zh.put(Key.FOCUS_SUFFIX, "&7，正在跟踪 &f{0}");
        TRANSLATIONS.put(Language.ZH, zh);

        Map<Key, String> fr = copy(en);
        fr.put(Key.NOT_IN_REPLAY, "&cVous n'êtes pas dans un monde de relecture.");
        fr.put(Key.USAGE_ENTER, "&cUtilisation : /replay enter <dimension> <yyyy-MM-dd_HH:mm> [joueur|uuid|me]");
        fr.put(Key.TIME_FORMAT_ENTER, "&cLe format de temps doit être yyyy-MM-dd_HH:mm, par exemple 2024-01-15_23:00");
        fr.put(Key.USAGE_SPEED, "&cUtilisation : /replay speed <0.5/1/2/4>");
        fr.put(Key.SPEED_VALUES, "&cLa vitesse doit être 0.5, 1, 2 ou 4.");
        fr.put(Key.USAGE_GOTO, "&cUtilisation : /replay goto <yyyy-MM-dd_HH:mm>");
        fr.put(Key.TIME_FORMAT_GOTO, "&cLe format de temps doit être yyyy-MM-dd_HH:mm, par exemple 2024-01-15_23:47");
        fr.put(Key.USAGE_FOCUS, "&cUtilisation : /replay focus <joueur|uuid|me>");
        fr.put(Key.PLAYER_NOT_FOUND, "&cJoueur introuvable dans la relecture actuelle : &f{0}");
        fr.put(Key.NO_LOADED_DIMENSIONS, "&7Aucune dimension chargée trouvée.");
        fr.put(Key.LIST_FAILED, "&cImpossible de lire la liste des relectures.");
        fr.put(Key.NO_RELOAD_PERMISSION, "&cVous n'avez pas la permission de recharger GlobalReplay.");
        fr.put(Key.CONFIG_RELOADED, "&aConfiguration rechargée.");
        fr.put(Key.NO_REPLAY_FILES, "&7{0} : aucun fichier de relecture trouvé.");
        fr.put(Key.SHARD_HEADER, "&b{0}&7 : un fichier = 60 minutes");
        fr.put(Key.PLAYER_ONLY, "&cCette commande doit être exécutée par un joueur.");
        fr.put(Key.HELP_TITLE, "&bCommandes GlobalReplay");
        fr.put(Key.HELP_ENTER, "&7/replay enter <dimension> <yyyy-MM-dd_HH:mm> [joueur|uuid|me]");
        fr.put(Key.HELP_FOCUS, "&7/replay focus <joueur|uuid|me>");
        fr.put(Key.HELP_LIST, "&7/replay list [dimension]");
        fr.put(Key.REPLAY_PAUSED, "&eRelecture en pause.");
        fr.put(Key.REPLAY_RESUMED, "&aRelecture reprise.");
        fr.put(Key.SPEED_SET, "&aVitesse de lecture définie sur &f{0}x");
        fr.put(Key.JUMPED, "&aDéplacement vers &f{0}");
        fr.put(Key.PLAYER_DIED, "Le joueur est mort");
        fr.put(Key.FOCUSED_PLAYER, "&aJoueur suivi : &f{0}");
        fr.put(Key.SERVER_OFFLINE, "&7Le serveur était hors ligne pendant {0} minutes");
        fr.put(Key.NO_ENTER_PERMISSION, "&cVous n'avez pas la permission d'entrer dans les mondes de relecture.");
        fr.put(Key.ALREADY_IN_REPLAY, "&cVous êtes déjà dans un monde de relecture.");
        fr.put(Key.DECOMPRESSING, "&eDécompression des fichiers de relecture...");
        fr.put(Key.READ_FAILED, "&cImpossible de lire le fichier de relecture.");
        fr.put(Key.EXITED_CACHE, "&aVous avez quitté le monde de relecture. Le cache temporaire sera supprimé après 5 minutes d'inactivité.");
        fr.put(Key.DECOMPLETE, "&aDécompression terminée, chargement du monde parallèle...");
        fr.put(Key.UNKNOWN_DIMENSION, "&cDimension ou monde inconnu : &f{0}");
        fr.put(Key.WORLD_CREATE_FAILED, "&cImpossible de créer le monde parallèle.");
        fr.put(Key.ENTERED_WORLD, "&aMonde parallèle ouvert &f{0}&a, &f{1}&a joueurs chargés{2}");
        fr.put(Key.FOCUS_SUFFIX, "&7, suivi de &f{0}");
        TRANSLATIONS.put(Language.FR, fr);

        Map<Key, String> es = copy(en);
        es.put(Key.NOT_IN_REPLAY, "&cNo estás en un mundo de repetición.");
        es.put(Key.USAGE_ENTER, "&cUso: /replay enter <dimension> <yyyy-MM-dd_HH:mm> [jugador|uuid|me]");
        es.put(Key.TIME_FORMAT_ENTER, "&cEl formato de hora debe ser yyyy-MM-dd_HH:mm, por ejemplo 2024-01-15_23:00");
        es.put(Key.USAGE_SPEED, "&cUso: /replay speed <0.5/1/2/4>");
        es.put(Key.SPEED_VALUES, "&cLa velocidad debe ser 0.5, 1, 2 o 4.");
        es.put(Key.USAGE_GOTO, "&cUso: /replay goto <yyyy-MM-dd_HH:mm>");
        es.put(Key.TIME_FORMAT_GOTO, "&cEl formato de hora debe ser yyyy-MM-dd_HH:mm, por ejemplo 2024-01-15_23:47");
        es.put(Key.USAGE_FOCUS, "&cUso: /replay focus <jugador|uuid|me>");
        es.put(Key.PLAYER_NOT_FOUND, "&cJugador no encontrado todavía en esta repetición: &f{0}");
        es.put(Key.NO_LOADED_DIMENSIONS, "&7No se encontraron dimensiones cargadas.");
        es.put(Key.LIST_FAILED, "&cNo se pudo leer la lista de repeticiones.");
        es.put(Key.NO_RELOAD_PERMISSION, "&cNo tienes permiso para recargar GlobalReplay.");
        es.put(Key.CONFIG_RELOADED, "&aConfiguración recargada.");
        es.put(Key.NO_REPLAY_FILES, "&7{0}: no se encontraron archivos de repetición.");
        es.put(Key.SHARD_HEADER, "&b{0}&7: un archivo = 60 minutos");
        es.put(Key.PLAYER_ONLY, "&cEste comando solo puede ejecutarlo un jugador.");
        es.put(Key.HELP_TITLE, "&bComandos de GlobalReplay");
        es.put(Key.HELP_ENTER, "&7/replay enter <dimension> <yyyy-MM-dd_HH:mm> [jugador|uuid|me]");
        es.put(Key.HELP_FOCUS, "&7/replay focus <jugador|uuid|me>");
        es.put(Key.HELP_LIST, "&7/replay list [dimension]");
        es.put(Key.REPLAY_PAUSED, "&eRepetición pausada.");
        es.put(Key.REPLAY_RESUMED, "&aRepetición reanudada.");
        es.put(Key.SPEED_SET, "&aVelocidad establecida en &f{0}x");
        es.put(Key.JUMPED, "&aSaltado a &f{0}");
        es.put(Key.PLAYER_DIED, "El jugador murió");
        es.put(Key.FOCUSED_PLAYER, "&aJugador enfocado: &f{0}");
        es.put(Key.SERVER_OFFLINE, "&7El servidor estuvo desconectado durante {0} minutos");
        es.put(Key.NO_ENTER_PERMISSION, "&cNo tienes permiso para entrar en mundos de repetición.");
        es.put(Key.ALREADY_IN_REPLAY, "&cYa estás en un mundo de repetición.");
        es.put(Key.DECOMPRESSING, "&eDescomprimiendo archivos de repetición...");
        es.put(Key.READ_FAILED, "&cNo se pudo leer el archivo de repetición.");
        es.put(Key.EXITED_CACHE, "&aSaliste del mundo de repetición. La caché temporal se eliminará tras 5 minutos sin uso.");
        es.put(Key.DECOMPLETE, "&aDescompresión completa, cargando mundo paralelo...");
        es.put(Key.UNKNOWN_DIMENSION, "&cDimensión o mundo desconocido: &f{0}");
        es.put(Key.WORLD_CREATE_FAILED, "&cNo se pudo crear el mundo paralelo.");
        es.put(Key.ENTERED_WORLD, "&aEntraste al mundo paralelo &f{0}&a, &f{1}&a jugadores cargados{2}");
        es.put(Key.FOCUS_SUFFIX, "&7, siguiendo a &f{0}");
        TRANSLATIONS.put(Language.ES, es);

        Map<Key, String> ru = copy(en);
        ru.put(Key.NOT_IN_REPLAY, "&cВы не находитесь в мире повтора.");
        ru.put(Key.USAGE_ENTER, "&cИспользование: /replay enter <dimension> <yyyy-MM-dd_HH:mm> [player|uuid|me]");
        ru.put(Key.TIME_FORMAT_ENTER, "&cФормат времени: yyyy-MM-dd_HH:mm, например 2024-01-15_23:00");
        ru.put(Key.USAGE_SPEED, "&cИспользование: /replay speed <0.5/1/2/4>");
        ru.put(Key.SPEED_VALUES, "&cСкорость должна быть 0.5, 1, 2 или 4.");
        ru.put(Key.USAGE_GOTO, "&cИспользование: /replay goto <yyyy-MM-dd_HH:mm>");
        ru.put(Key.TIME_FORMAT_GOTO, "&cФормат времени: yyyy-MM-dd_HH:mm, например 2024-01-15_23:47");
        ru.put(Key.USAGE_FOCUS, "&cИспользование: /replay focus <player|uuid|me>");
        ru.put(Key.PLAYER_NOT_FOUND, "&cИгрок пока не найден в текущем повторе: &f{0}");
        ru.put(Key.NO_LOADED_DIMENSIONS, "&7Загруженные измерения не найдены.");
        ru.put(Key.LIST_FAILED, "&cНе удалось прочитать список повторов.");
        ru.put(Key.NO_RELOAD_PERMISSION, "&cУ вас нет прав на перезагрузку GlobalReplay.");
        ru.put(Key.CONFIG_RELOADED, "&aКонфигурация перезагружена.");
        ru.put(Key.NO_REPLAY_FILES, "&7{0}: файлы повторов не найдены.");
        ru.put(Key.SHARD_HEADER, "&b{0}&7: один файл = 60 минут");
        ru.put(Key.PLAYER_ONLY, "&cЭту команду может выполнить только игрок.");
        ru.put(Key.HELP_TITLE, "&bКоманды GlobalReplay");
        ru.put(Key.REPLAY_PAUSED, "&eПовтор приостановлен.");
        ru.put(Key.REPLAY_RESUMED, "&aПовтор продолжен.");
        ru.put(Key.SPEED_SET, "&aСкорость воспроизведения: &f{0}x");
        ru.put(Key.JUMPED, "&aПереход к &f{0}");
        ru.put(Key.PLAYER_DIED, "Игрок погиб");
        ru.put(Key.FOCUSED_PLAYER, "&aФокус на игроке повтора &f{0}");
        ru.put(Key.SERVER_OFFLINE, "&7Сервер был офлайн {0} минут");
        ru.put(Key.NO_ENTER_PERMISSION, "&cУ вас нет прав на вход в миры повтора.");
        ru.put(Key.ALREADY_IN_REPLAY, "&cВы уже находитесь в мире повтора.");
        ru.put(Key.DECOMPRESSING, "&eРаспаковка файлов повтора...");
        ru.put(Key.READ_FAILED, "&cНе удалось прочитать файл повтора.");
        ru.put(Key.EXITED_CACHE, "&aВы вышли из мира повтора. Временный кэш будет удален после 5 минут простоя.");
        ru.put(Key.DECOMPLETE, "&aРаспаковка завершена, загрузка параллельного мира...");
        ru.put(Key.UNKNOWN_DIMENSION, "&cНеизвестное измерение или мир: &f{0}");
        ru.put(Key.WORLD_CREATE_FAILED, "&cНе удалось создать параллельный мир.");
        ru.put(Key.ENTERED_WORLD, "&aВход в параллельный мир &f{0}&a, загружено игроков: &f{1}{2}");
        ru.put(Key.FOCUS_SUFFIX, "&7, фокус на &f{0}");
        TRANSLATIONS.put(Language.RU, ru);

        Map<Key, String> ar = copy(en);
        ar.put(Key.NOT_IN_REPLAY, "&cأنت لست داخل عالم إعادة.");
        ar.put(Key.USAGE_ENTER, "&cالاستخدام: /replay enter <dimension> <yyyy-MM-dd_HH:mm> [player|uuid|me]");
        ar.put(Key.TIME_FORMAT_ENTER, "&cصيغة الوقت يجب أن تكون yyyy-MM-dd_HH:mm، مثال 2024-01-15_23:00");
        ar.put(Key.USAGE_SPEED, "&cالاستخدام: /replay speed <0.5/1/2/4>");
        ar.put(Key.SPEED_VALUES, "&cسرعة التشغيل يجب أن تكون 0.5 أو 1 أو 2 أو 4.");
        ar.put(Key.USAGE_GOTO, "&cالاستخدام: /replay goto <yyyy-MM-dd_HH:mm>");
        ar.put(Key.TIME_FORMAT_GOTO, "&cصيغة الوقت يجب أن تكون yyyy-MM-dd_HH:mm، مثال 2024-01-15_23:47");
        ar.put(Key.USAGE_FOCUS, "&cالاستخدام: /replay focus <player|uuid|me>");
        ar.put(Key.PLAYER_NOT_FOUND, "&cلم يتم العثور على اللاعب في هذه الإعادة بعد: &f{0}");
        ar.put(Key.NO_LOADED_DIMENSIONS, "&7لم يتم العثور على أبعاد محملة.");
        ar.put(Key.LIST_FAILED, "&cتعذرت قراءة قائمة الإعادات.");
        ar.put(Key.NO_RELOAD_PERMISSION, "&cلا تملك صلاحية إعادة تحميل GlobalReplay.");
        ar.put(Key.CONFIG_RELOADED, "&aتمت إعادة تحميل الإعدادات.");
        ar.put(Key.NO_REPLAY_FILES, "&7{0}: لا توجد ملفات إعادة.");
        ar.put(Key.SHARD_HEADER, "&b{0}&7: ملف واحد = 60 دقيقة");
        ar.put(Key.PLAYER_ONLY, "&cهذا الأمر للاعبين فقط.");
        ar.put(Key.HELP_TITLE, "&bأوامر GlobalReplay");
        ar.put(Key.REPLAY_PAUSED, "&eتم إيقاف الإعادة مؤقتا.");
        ar.put(Key.REPLAY_RESUMED, "&aتم استئناف الإعادة.");
        ar.put(Key.SPEED_SET, "&aتم ضبط سرعة التشغيل إلى &f{0}x");
        ar.put(Key.JUMPED, "&aتم الانتقال إلى &f{0}");
        ar.put(Key.PLAYER_DIED, "مات اللاعب");
        ar.put(Key.FOCUSED_PLAYER, "&aتم التركيز على لاعب الإعادة &f{0}");
        ar.put(Key.SERVER_OFFLINE, "&7كان الخادم غير متصل لمدة {0} دقيقة");
        ar.put(Key.NO_ENTER_PERMISSION, "&cلا تملك صلاحية دخول عوالم الإعادة.");
        ar.put(Key.ALREADY_IN_REPLAY, "&cأنت داخل عالم إعادة بالفعل.");
        ar.put(Key.DECOMPRESSING, "&eجار فك ضغط ملفات الإعادة...");
        ar.put(Key.READ_FAILED, "&cتعذرت قراءة ملف الإعادة.");
        ar.put(Key.EXITED_CACHE, "&aخرجت من عالم الإعادة. سيتم حذف الكاش المؤقت بعد 5 دقائق من عدم الاستخدام.");
        ar.put(Key.DECOMPLETE, "&aاكتمل فك الضغط، جار تحميل العالم الموازي...");
        ar.put(Key.UNKNOWN_DIMENSION, "&cبعد أو عالم غير معروف: &f{0}");
        ar.put(Key.WORLD_CREATE_FAILED, "&cتعذر إنشاء العالم الموازي.");
        ar.put(Key.ENTERED_WORLD, "&aدخلت العالم الموازي &f{0}&a، تم تحميل &f{1}&a لاعبين{2}");
        ar.put(Key.FOCUS_SUFFIX, "&7، التركيز على &f{0}");
        TRANSLATIONS.put(Language.AR, ar);
    }

    private Messages() {
    }

    public static void send(ReplayConfig config, CommandSender sender, Key key, Object... args) {
        sender.sendMessage(text(config, sender, key, args));
    }

    public static String text(ReplayConfig config, CommandSender sender, Key key, Object... args) {
        return config.message(raw(sender, key, args));
    }

    public static String raw(CommandSender sender, Key key, Object... args) {
        String template = TRANSLATIONS.getOrDefault(language(sender), TRANSLATIONS.get(Language.EN))
                .getOrDefault(key, TRANSLATIONS.get(Language.EN).get(key));
        String result = template == null ? key.name() : template;
        for (int index = 0; index < args.length; index++) {
            result = result.replace("{" + index + "}", String.valueOf(args[index]));
        }
        return result;
    }

    private static Language language(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            return Language.EN;
        }

        String locale = player.getLocale();
        if (locale == null || locale.isBlank()) {
            return Language.EN;
        }

        String normalized = locale.toLowerCase(Locale.ROOT);
        if (normalized.startsWith("zh")) {
            return Language.ZH;
        }
        if (normalized.startsWith("fr")) {
            return Language.FR;
        }
        if (normalized.startsWith("es")) {
            return Language.ES;
        }
        if (normalized.startsWith("ru")) {
            return Language.RU;
        }
        if (normalized.startsWith("ar")) {
            return Language.AR;
        }
        return Language.EN;
    }

    private static Map<Key, String> copy(Map<Key, String> source) {
        return new EnumMap<>(source);
    }

    private enum Language {
        EN,
        ZH,
        FR,
        ES,
        RU,
        AR
    }

    public enum Key {
        NOT_IN_REPLAY,
        USAGE_ENTER,
        TIME_FORMAT_ENTER,
        USAGE_SPEED,
        SPEED_VALUES,
        USAGE_GOTO,
        TIME_FORMAT_GOTO,
        USAGE_FOCUS,
        PLAYER_NOT_FOUND,
        NO_LOADED_DIMENSIONS,
        LIST_FAILED,
        NO_RELOAD_PERMISSION,
        CONFIG_RELOADED,
        NO_REPLAY_FILES,
        SHARD_HEADER,
        PLAYER_ONLY,
        HELP_TITLE,
        HELP_ENTER,
        HELP_PAUSE,
        HELP_SPEED,
        HELP_GOTO,
        HELP_FOCUS,
        HELP_EXIT,
        HELP_LIST,
        HELP_RELOAD,
        REPLAY_PAUSED,
        REPLAY_RESUMED,
        SPEED_SET,
        JUMPED,
        PLAYER_DIED,
        FOCUSED_PLAYER,
        SERVER_OFFLINE,
        NO_ENTER_PERMISSION,
        ALREADY_IN_REPLAY,
        DECOMPRESSING,
        READ_FAILED,
        EXITED_CACHE,
        DECOMPLETE,
        UNKNOWN_DIMENSION,
        WORLD_CREATE_FAILED,
        ENTERED_WORLD,
        FOCUS_SUFFIX
    }
}
