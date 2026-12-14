package com.dasi.ppt.agent.domain.shared.entity;

import com.dasi.ppt.agent.domain.shared.enumeration.OutlineNodeType;
import lombok.*;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Builder
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Outline {
    private List<Page> pages;
    private List<Chapter> chapters;

    @Builder
    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Chapter {
        private String id;
        private String title;
        private List<Page> pages;
        private List<Section> sections;
    }

    @Builder
    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Section {
        private String id;
        private String title;
        private List<Page> pages;
    }

    @Builder
    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Page {
        private String id;
        private String title;
    }

    public Set<String> slideIds() {
        Set<String> slideIds = new LinkedHashSet<>();
        for (Page page : pages) {
            slideIds.add(page.id);
        }
        for (Chapter chapter : chapters) {
            for (Page page : chapter.pages) {
                slideIds.add(page.id);
            }
            for (Section section : chapter.sections) {
                for (Page page : section.pages) {
                    slideIds.add(page.id);
                }
            }
        }
        return slideIds;
    }

    public Set<String> nodeIds() {
        Set<String> nodeIds = new LinkedHashSet<>();
        for (Page page : pages) {
            nodeIds.add(page.id);
        }
        for (Chapter chapter : chapters) {
            nodeIds.add(chapter.id);
            for (Page page : chapter.pages) {
                nodeIds.add(page.id);
            }
            for (Section section : chapter.sections) {
                nodeIds.add(section.id);
                for (Page page : section.pages) {
                    nodeIds.add(page.id);
                }
            }
        }
        return nodeIds;
    }

    public Map<String, String> chapterTitlesBySlideId() {
        return titlesBySlideId(OutlineNodeType.CHAPTER);
    }

    public Map<String, String> sectionTitlesBySlideId() {
        return titlesBySlideId(OutlineNodeType.SECTION);
    }

    public Map<String, String> pageTitlesBySlideId() {
        return titlesBySlideId(OutlineNodeType.SLIDE);
    }

    private Map<String, String> titlesBySlideId(OutlineNodeType type) {
        Map<String, String> titles = new LinkedHashMap<>();
        boolean usePageTitle = type == OutlineNodeType.SLIDE;
        for (Page page : pages) {
            titles.put(page.id, usePageTitle ? page.title : null);
        }
        for (Chapter chapter : chapters) {
            String chapterTitle = type == OutlineNodeType.CHAPTER ? chapter.title : null;
            for (Page page : chapter.pages) {
                titles.put(page.id, usePageTitle ? page.title : chapterTitle);
            }
            for (Section section : chapter.sections) {
                String parentTitle = type == OutlineNodeType.SECTION ? section.title : chapterTitle;
                for (Page page : section.pages) {
                    titles.put(page.id, usePageTitle ? page.title : parentTitle);
                }
            }
        }
        return titles;
    }
}
