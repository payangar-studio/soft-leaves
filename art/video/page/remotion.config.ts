import { Config } from '@remotion/cli/config';

// The defaults blur the edges of pixel art.
Config.setJpegQuality(95);
Config.setCrf(16);
Config.setOverwriteOutput(true);
