import { Video } from '@remotion/media';
import { AbsoluteFill, staticFile } from 'remotion';

export type ClipProps = { shot: string };

/** A shot as it was filmed: the clips of the page have neither title nor sound. */
export const Clip = ({ shot }: ClipProps) => (
  <AbsoluteFill>
    <Video src={staticFile(`${shot}.mp4`)} muted />
  </AbsoluteFill>
);
