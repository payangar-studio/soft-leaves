import { Composition } from 'remotion';
import { Clip } from './Clip';

/** The clips of the project page, in its order, with their length in frames, at 60 per second. */
const CLIPS = {
  moving: 246,
  inside: 342,
  fall: 270,
  leaves: 300,
  mobs: 252,
  shaders: 246,
};

/** `mod video export page --composition <id>` renders one of them. */
export const Root = () => (
  <>
    {Object.entries(CLIPS).map(([id, duration]) => (
      <Composition
        key={id}
        id={id}
        component={Clip}
        defaultProps={{ shot: id }}
        durationInFrames={duration}
        fps={60}
        width={1920}
        height={1080}
      />
    ))}
  </>
);
