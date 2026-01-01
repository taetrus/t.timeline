package com.kk.timeline.dto;

/**
 * Request payload for generating JSX timeline previews.
 *
 * @param layoutGoal  description of the desired layout or visualization outcome
 * @param dataSample  JSON-like sample of the timeline data to render
 * @param designHints optional styling or UX guidance to incorporate
 */
public record TimelineJsxRequest(
    String layoutGoal,
    String dataSample,
    String designHints
) {}
