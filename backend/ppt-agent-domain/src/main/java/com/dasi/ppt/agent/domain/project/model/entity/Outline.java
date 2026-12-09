package com.dasi.ppt.agent.domain.project.model.entity;

import lombok.*;

import java.util.LinkedHashSet;
import java.util.List;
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

    public String findChapterTitle(String slideId) {
        for (Chapter chapter : chapters) {
            if (chapter.pages.stream().anyMatch(page -> slideId.equals(page.id))) {
                return chapter.title;
            }
            for (Section section : chapter.sections) {
                if (section.pages.stream().anyMatch(page -> slideId.equals(page.id))) {
                    return chapter.title;
                }
            }
        }
        return null;
    }
}
