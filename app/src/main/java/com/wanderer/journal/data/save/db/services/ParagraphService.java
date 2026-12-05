package com.wanderer.journal.data.save.db.services;

import android.content.Context;
import android.location.Location;
import android.net.Uri;
import android.util.Pair;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.sqlite.db.SimpleSQLiteQuery;

import com.hjq.permissions.XXPermissions;
import com.hjq.permissions.permission.PermissionLists;
import com.wanderer.journal.auxiliary.classes.DiaryLength;
import com.wanderer.journal.data.save.db.DiaryDb;
import com.wanderer.journal.data.save.db.daos.MediaDao;
import com.wanderer.journal.data.save.db.daos.ParagraphDao;
import com.wanderer.journal.data.save.db.entities.MediaEntity;
import com.wanderer.journal.data.save.db.entities.ParagraphEntity;
import com.wanderer.journal.helpers.file.FileHelper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Single;

public class ParagraphService {
    /**
     * 插入新日记段落并插入新添加的媒体
     *
     * @param startDate              写日记界面的起始日期
     * @param paragraph              新段落实体
     * @param mediaUriList              媒体 [Uri] 列表
     * @param location               段落的位置信息
     * @param isHiddenParagraphShown 隐藏的段落是否显示
     * @param context                上下文
     * @return {@link Completable}实例，订阅后执行段落插入逻辑
     */
    public static Single<Integer> addParagraph(
            LocalDate startDate,
            @NonNull ParagraphEntity paragraph,
            List<Uri> mediaUriList,
            @Nullable Location location,
            boolean isHiddenParagraphShown,
            Context context
    ) {
//        paragraph.setContent(paragraph.getContent().trim());
        return Single.fromCallable(() -> {
            DiaryDb db = DiaryDb.getInstance(context);
            if (!paragraph.getContent().isEmpty()) {
                Pair<Boolean, Location> locationPair;
                if (location != null) {
                    boolean isFineLocation = XXPermissions.isGrantedPermission(context, PermissionLists.getAccessFineLocationPermission());
                    locationPair = new Pair<>(isFineLocation, location);
                } else {
                    locationPair = null;
                }

                ParagraphDao paragraphDao = db.paragraphDao();
                return paragraphDao.addParagraph(startDate, paragraph, mediaUriList, locationPair, isHiddenParagraphShown, db.mediaDao());
            } else {
                return -1;
            }
        });
    }

    /**
     * 更新段落并插入新添加的媒体
     *
     * @param paragraph 更新后的段落
     * @param mediaList 最终的媒体列表
     * @param location  段落的位置信息
     * @param context   上下文
     * @return {@link Completable}实例，订阅后执行段落插入逻辑
     */
    public static Completable modifyParagraph(
            ParagraphEntity paragraph,
            List<MediaEntity> mediaList,
            @Nullable Location location,
            Context context
    ) {
        return Completable.fromAction(() -> {
            DiaryDb db = DiaryDb.getInstance(context);
            ParagraphDao paragraphDao = db.paragraphDao();

            Pair<Boolean, Location> locationPair;
            if (location != null) {
                boolean isFineLocation = XXPermissions.isGrantedPermission(context, PermissionLists.getAccessFineLocationPermission());
                locationPair = new Pair<>(isFineLocation, location);
            } else {
                locationPair = null;
            }
            Set<Uri> oldMediaUriSet = paragraphDao.modifyParagraph(paragraph, mediaList, locationPair, db.mediaDao());

            //删除旧媒体文件
            if (oldMediaUriSet != null) {
                for (Uri uri : oldMediaUriSet) {
                    FileHelper.deleteFile(uri, context);
                }
            }
        });
    }

    /**
     * 根据段落编号更新创建时间
     *
     * @param paragraphId            需要更新的段落的编号
     * @param startDate              列表中最开始的日期
     * @param newCreateTime          更新后的创建时间
     * @param isHiddenParagraphShown 隐藏的段落是否显示
     * @param db                     数据库实例
     * @return 更新后段落在列表中的下标
     */
    public static Single<Integer> modifyCreateTime(
            long paragraphId,
            LocalDate startDate,
            LocalTime newCreateTime,
            boolean isHiddenParagraphShown,
            DiaryDb db
    ) {
        return Single.defer(() -> {
            ParagraphDao dao = db.paragraphDao();
            int pos = dao.modifyCreateTime(startDate, newCreateTime, paragraphId, isHiddenParagraphShown);
            return Single.just(pos);
        });
    }

    /**
     * 删除段落的同时删除其绑定的媒体文件
     *
     * @param paragraph 待删除的段落
     * @param context   上下文
     * @return {@link Completable}实例，订阅后执行段落删除逻辑
     */
    public static Completable deleteParagraphAndMedia(
            ParagraphEntity paragraph,
            Context context
    ) {
        return Completable.fromAction(() -> {
            DiaryDb db = DiaryDb.getInstance(context);
            MediaDao mediaDao = db.mediaDao();
            ParagraphDao paragraphDao = db.paragraphDao();

            //删除媒体文件
            List<MediaEntity> mediasToBeDeleted = mediaDao.getMediaByParagraphId(paragraph.getParagraphId());
            for (MediaEntity media : mediasToBeDeleted) {
                Uri mediaUri = media.getFileUri();
                FileHelper.deleteFile(mediaUri, context);
            }

            //删除数据库中的记录
            paragraphDao.deleteParagraph(paragraph);
        });
    }

    /**
     * 获取日记平均长度、最大长度
     *
     * @param db 数据库实例
     * @return 包含日记长度等数据的实例
     */
    public static Flowable<DiaryLength> getDiaryLengthData(@NonNull DiaryDb db) {
        ParagraphDao paragraphDao = db.paragraphDao();
        return Flowable.zip(
                paragraphDao.getMaxDiaryLengthFlowable(),
                paragraphDao.getAverageDiaryLengthFlowable(),
                DiaryLength::new
        );
    }

    /**
     * 获取匹配搜索的段落的编号
     *
     * @param keywordList            搜索关键词列表
     * @param emotionWhiteList       情绪标签白名单（如果传入空集合，代表不限制情绪，只按关键词搜索）
     * @param useMediaFilter         是否需要由媒体文件
     * @param isHiddenParagraphShown 隐藏的段落是否显示
     * @param isAndMode              多词搜索模式是否为“与”模式
     * @param db                     数据库实例
     * @return 包含所有匹配搜索的段落编号列表
     */
    @NonNull
    public static Flowable<List<Long>> getSearchMatchedParagraphPositionsFlowableInternal(
            List<String> keywordList,
            Map<Long, Integer> emotionWhiteList,
            boolean useMediaFilter,
            boolean useLocationFilter,
            boolean isHiddenParagraphShown,
            boolean isAndMode,
            @NonNull DiaryDb db
    ) {
        ParagraphDao paragraphDao = db.paragraphDao();
        StringBuilder sql = new StringBuilder("SELECT p.paragraphId FROM paragraphs p WHERE 1=1 ");

        if (!isHiddenParagraphShown) {
            sql.append(" AND p.privacyType != 2 ");
        }

        List<Object> args = getSearchArgs(keywordList, emotionWhiteList, sql, isAndMode);

        //媒体
        if (useMediaFilter) {
            sql.append(" AND p.paragraphId IN (SELECT parentParagraphId FROM medias)");
        }

        //位置
        if (useLocationFilter) {
            sql.append(" AND p.paragraphId IN (SELECT paragraphId FROM locations)");
        }

        SimpleSQLiteQuery rawQuery = new SimpleSQLiteQuery(sql.toString(), args.toArray());
        return paragraphDao.getSearchMatchedParagraphIdsRaw(rawQuery);
    }

    /**
     * 获取搜索参数
     *
     * @param keywordList      搜索关键词列表
     * @param emotionWhiteList 情绪标签白名单
     * @param sql              SQL 语句构建器
     * @param isAndMode        多词搜索模式是否为“与”模式
     * @return 匹配 SQL 中参数通配符的参数列表
     */
    @NonNull
    private static List<Object> getSearchArgs(List<String> keywordList, Map<Long, Integer> emotionWhiteList, StringBuilder sql, boolean isAndMode) {
        List<Object> args = new ArrayList<>();

        // 2. 动态拼接多词内容过滤 (LIKE 方案)
        boolean useContentFilter = keywordList != null && !keywordList.isEmpty();
        if (useContentFilter) {
            sql.append(" AND (");   //用括号闭合内容搜索
            String joiner = isAndMode ? " AND " : " OR ";

            // 按空格拆分出多个关键词
            int index = 0;
            for (String keyword : keywordList) {
                if (!keyword.isEmpty()) {
                    // 转义处理，防止用户输入 % 或 _ 导致逻辑崩溃
                    String safeKeyword = keyword.replace("/", "//")
                            .replace("%", "/%")
                            .replace("_", "/_");

                    // 每一个关键词都生成一个独立的 AND LIKE 条件，确保“同时包含”
                    sql.append(" content LIKE ? ESCAPE '/'");
                    args.add("%" + safeKeyword + "%");

                    if (index < keywordList.size() - 1) {
                        sql.append(joiner);
                    }
                }

                index++;
            }

            sql.append(")");
        }

        // 3. 动态拼接情绪标签过滤
        boolean useEmotionFilter = emotionWhiteList != null && !emotionWhiteList.isEmpty();
        if (useEmotionFilter) {
            // 存在任意一个白名单情绪，且该段落中该情绪的 degree >= 阈值，即命中
            sql.append(" AND EXISTS (SELECT 1 FROM emotionParagraphCrossRef ref WHERE ref.paragraphId = p.paragraphId AND (");
            int i = 0;
            int size = emotionWhiteList.size();
            for (Map.Entry<Long, Integer> entry : emotionWhiteList.entrySet()) {
                sql.append("(ref.emotionId = ? AND ref.degree >= ?)");
                args.add(entry.getKey());     // emotionId
                args.add(entry.getValue());   // 最低等级阈值
                if (i < size - 1) sql.append(" OR ");
                i++;
            }
            sql.append("))");
        }
        return args;
    }
}
