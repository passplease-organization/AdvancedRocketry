package passplease.advancedRocketry.tile;

import passplease.advancedRocketry.item.BaseDataItem.Research;

/** Server-side research transfer. Return only the number of points actually moved. */
public interface ResearchPort {
    int take(Research type, int limit);
    default int put(Research type, int limit) { return 0; }
}
