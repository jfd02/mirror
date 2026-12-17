// Translated from frameworks/base/libs/hwui/jni/Path.cpp (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// SPDX-License-Identifier: Apache-2.0
/* libs/android_runtime/android/graphics/Path.cpp
**
** Copyright 2006, The Android Open Source Project
**
** Licensed under the Apache License, Version 2.0 (the "License");
** you may not use this file except in compliance with the License.
** You may obtain a copy of the License at
**
**     http://www.apache.org/licenses/LICENSE-2.0
**
** Unless required by applicable law or agreed to in writing, software
** distributed under the License is distributed on an "AS IS" BASIS,
** WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
** See the License for the specific language governing permissions and
** limitations under the License.
*/

// Path.approximate from frameworks/base/libs/hwui/jni/Path.cpp (android-17.0.0_r2).
#include <SkGeometry.h>
#include <SkPath.h>
#include <SkPathIter.h>
#include <cstdlib>
#include <emscripten/emscripten.h>
#include <map>
#include <vector>

namespace {

typedef SkPoint (*bezierCalculation)(float t, const SkPoint* points);

static void addMove(std::vector<SkPoint>& segmentPoints, std::vector<float>& lengths,
        const SkPoint& point) {
    float length = 0;
    if (!lengths.empty()) {
        length = lengths.back();
    }
    segmentPoints.push_back(point);
    lengths.push_back(length);
}

static void addLine(std::vector<SkPoint>& segmentPoints, std::vector<float>& lengths,
        const SkPoint& toPoint) {
    if (segmentPoints.empty()) {
        segmentPoints.push_back(SkPoint::Make(0, 0));
        lengths.push_back(0);
    } else if (segmentPoints.back() == toPoint) {
        return; // Empty line
    }
    float length = lengths.back() + SkPoint::Distance(segmentPoints.back(), toPoint);
    segmentPoints.push_back(toPoint);
    lengths.push_back(length);
}

static float cubicCoordinateCalculation(float t, float p0, float p1, float p2, float p3) {
    float oneMinusT = 1 - t;
    float oneMinusTSquared = oneMinusT * oneMinusT;
    float oneMinusTCubed = oneMinusTSquared * oneMinusT;
    float tSquared = t * t;
    float tCubed = tSquared * t;
    return (oneMinusTCubed * p0) + (3 * oneMinusTSquared * t * p1)
            + (3 * oneMinusT * tSquared * p2) + (tCubed * p3);
}

static SkPoint cubicBezierCalculation(float t, const SkPoint* points) {
    float x = cubicCoordinateCalculation(t, points[0].x(), points[1].x(),
        points[2].x(), points[3].x());
    float y = cubicCoordinateCalculation(t, points[0].y(), points[1].y(),
        points[2].y(), points[3].y());
    return SkPoint::Make(x, y);
}

static float quadraticCoordinateCalculation(float t, float p0, float p1, float p2) {
    float oneMinusT = 1 - t;
    return oneMinusT * ((oneMinusT * p0) + (t * p1)) + t * ((oneMinusT * p1) + (t * p2));
}

static SkPoint quadraticBezierCalculation(float t, const SkPoint* points) {
    float x = quadraticCoordinateCalculation(t, points[0].x(), points[1].x(), points[2].x());
    float y = quadraticCoordinateCalculation(t, points[0].y(), points[1].y(), points[2].y());
    return SkPoint::Make(x, y);
}

// Subdivide a section of the Bezier curve, set the mid-point and the mid-t value.
// Returns true if further subdivision is necessary as defined by errorSquared.
static bool subdividePoints(const SkPoint* points, bezierCalculation bezierFunction,
        float t0, const SkPoint &p0, float t1, const SkPoint &p1,
        float& midT, SkPoint &midPoint, float errorSquared) {
    midT = (t1 + t0) / 2;
    float midX = (p1.x() + p0.x()) / 2;
    float midY = (p1.y() + p0.y()) / 2;

    midPoint = (*bezierFunction)(midT, points);
    float xError = midPoint.x() - midX;
    float yError = midPoint.y() - midY;
    float midErrorSquared = (xError * xError) + (yError * yError);
    return midErrorSquared > errorSquared;
}

// Divides Bezier curves until linear interpolation is very close to accurate, using
// errorSquared as a metric. Cubic Bezier curves can have an inflection point that improperly
// short-circuit subdivision. If you imagine an S shape, the top and bottom points being the
// starting and end points, linear interpolation would mark the center where the curve places
// the point. It is clearly not the case that we can linearly interpolate at that point.
// doubleCheckDivision forces a second examination between subdivisions to ensure that linear
// interpolation works.
static void addBezier(const SkPoint* points,
        bezierCalculation bezierFunction, std::vector<SkPoint>& segmentPoints,
        std::vector<float>& lengths, float errorSquared, bool doubleCheckDivision) {
    typedef std::map<float, SkPoint> PointMap;
    PointMap tToPoint;

    tToPoint[0] = (*bezierFunction)(0, points);
    tToPoint[1] = (*bezierFunction)(1, points);

    PointMap::iterator iter = tToPoint.begin();
    PointMap::iterator next = iter;
    ++next;
    while (next != tToPoint.end()) {
        bool needsSubdivision = true;
        SkPoint midPoint;
        do {
            float midT;
            needsSubdivision = subdividePoints(points, bezierFunction, iter->first,
                iter->second, next->first, next->second, midT, midPoint, errorSquared);
            if (!needsSubdivision && doubleCheckDivision) {
                SkPoint quarterPoint;
                float quarterT;
                needsSubdivision = subdividePoints(points, bezierFunction, iter->first,
                    iter->second, midT, midPoint, quarterT, quarterPoint, errorSquared);
                if (needsSubdivision) {
                    // Found an inflection point. No need to double-check.
                    doubleCheckDivision = false;
                }
            }
            if (needsSubdivision && midT > iter->first && midT < next->first) {
                next = tToPoint.insert(iter, PointMap::value_type(midT, midPoint));
            } else {
                needsSubdivision = false;
            }
        } while (needsSubdivision);
        iter = next;
        next++;
    }

    // Now that each division can use linear interpolation with less than the allowed error
    for (iter = tToPoint.begin(); iter != tToPoint.end(); ++iter) {
        addLine(segmentPoints, lengths, iter->second);
    }
}

static void createVerbSegments(const SkPathIter::Rec& pathRec,
                               std::vector<SkPoint>& segmentPoints, std::vector<float>& lengths,
                               float errorSquared, float errorConic) {
    switch (pathRec.fVerb) {
        case SkPathVerb::kMove:
            addMove(segmentPoints, lengths, pathRec.fPoints[0]);
            break;
        case SkPathVerb::kClose:
            addLine(segmentPoints, lengths, pathRec.fPoints[1]);
            break;
        case SkPathVerb::kLine:
            addLine(segmentPoints, lengths, pathRec.fPoints[1]);
            break;
        case SkPathVerb::kQuad:
            addBezier(pathRec.fPoints.data(), quadraticBezierCalculation, segmentPoints,
                      lengths, errorSquared, false);
            break;
        case SkPathVerb::kCubic:
            addBezier(pathRec.fPoints.data(), cubicBezierCalculation, segmentPoints, lengths,
                      errorSquared, true);
            break;
        case SkPathVerb::kConic: {
            SkAutoConicToQuads converter;
            const SkPoint* quads = converter.computeQuads(pathRec.fPoints.data(),
                                                          pathRec.fConicWeight, errorConic);
            for (int i = 0; i < converter.countQuads(); i++) {
                // Note: offset each subsequent quad by 2, since end points are shared
                const SkPoint* quad = quads + i * 2;
                addBezier(quad, quadraticBezierCalculation, segmentPoints, lengths,
                    errorConic, false);
            }
            break;
        }
        default:
            static_assert(SkPath::kMove_Verb == 0
                            && SkPath::kLine_Verb == 1
                            && SkPath::kQuad_Verb == 2
                            && SkPath::kConic_Verb == 3
                            && SkPath::kCubic_Verb == 4
                            && SkPath::kClose_Verb == 5
                            && SkPath::kDone_Verb == 6,
                    "Path enum changed, new types may have been added.");
            break;
    }
}

}  // namespace

extern "C" EMSCRIPTEN_KEEPALIVE float* at_path_approximate(const SkPath* path,
        float acceptableError, int* size) {
    auto pathIter = path->iter();
    std::vector<SkPoint> segmentPoints;
    std::vector<float> lengths;
    float errorSquared = acceptableError * acceptableError;
    float errorConic = acceptableError / 2; // somewhat arbitrary

    while (auto rec = pathIter.next()) {
        createVerbSegments(*rec, segmentPoints, lengths, errorSquared, errorConic);
    }

    if (segmentPoints.empty()) {
        if (path->verbs().size() == 1) {
            addMove(segmentPoints, lengths, path->points()[0]);
        } else {
            // Invalid or empty path. Fall back to point(0,0)
            addMove(segmentPoints, lengths, SkPoint());
        }
    }

    float totalLength = lengths.back();
    if (totalLength == 0) {
        // Lone Move instructions should still be able to animate at the same value.
        segmentPoints.push_back(segmentPoints.back());
        lengths.push_back(1);
        totalLength = 1;
    }

    size_t numPoints = segmentPoints.size();
    size_t approximationArraySize = numPoints * 3;

    auto* approximation = static_cast<float*>(std::malloc(approximationArraySize * sizeof(float)));
    if (!approximation) return nullptr;

    int approximationIndex = 0;
    for (size_t i = 0; i < numPoints; i++) {
        const SkPoint& point = segmentPoints[i];
        approximation[approximationIndex++] = lengths[i] / totalLength;
        approximation[approximationIndex++] = point.x();
        approximation[approximationIndex++] = point.y();
    }

    *size = approximationArraySize;
    return approximation;
}
