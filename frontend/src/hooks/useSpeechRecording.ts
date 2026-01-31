import { useState, useRef, useCallback, useEffect } from 'react';
import { RecordingState, TranscriptionResult } from '../types';
import { speechApi } from '../api';

interface UseSpeechRecordingOptions {
  onTranscriptionComplete?: (text: string) => void;
  onError?: (error: string) => void;
  language?: string;
}

interface UseSpeechRecordingReturn {
  recordingState: RecordingState;
  toggleRecording: () => void;
  error: string | null;
  isSupported: boolean;
  lastTranscription: string | null;
}

export function useSpeechRecording(options: UseSpeechRecordingOptions = {}): UseSpeechRecordingReturn {
  const { onTranscriptionComplete, onError, language } = options;

  const [recordingState, setRecordingState] = useState<RecordingState>('idle');
  const [error, setError] = useState<string | null>(null);
  const [lastTranscription, setLastTranscription] = useState<string | null>(null);
  const [isSupported, setIsSupported] = useState(true);

  const mediaRecorderRef = useRef<MediaRecorder | null>(null);
  const chunksRef = useRef<Blob[]>([]);
  const streamRef = useRef<MediaStream | null>(null);

  // Check browser support
  useEffect(() => {
    const hasMediaDevices = typeof navigator !== 'undefined' &&
      typeof navigator.mediaDevices !== 'undefined' &&
      typeof navigator.mediaDevices.getUserMedia === 'function';
    const hasMediaRecorder = typeof window !== 'undefined' &&
      typeof window.MediaRecorder === 'function';
    const supported = hasMediaDevices && hasMediaRecorder;
    setIsSupported(supported);
    if (!supported) {
      setError('Speech recording is not supported in this browser');
    }
  }, []);

  const stopMediaStream = useCallback(() => {
    if (streamRef.current) {
      streamRef.current.getTracks().forEach(track => track.stop());
      streamRef.current = null;
    }
  }, []);

  const handleTranscription = useCallback(async (audioBlob: Blob) => {
    setRecordingState('transcribing');
    setError(null);

    try {
      console.log('[Speech] Sending audio for transcription:', audioBlob.size, 'bytes');
      const result: TranscriptionResult = await speechApi.transcribe(audioBlob, language);

      if (result.success && result.text) {
        console.log('[Speech] Transcription successful:', result.text);
        setLastTranscription(result.text);
        if (onTranscriptionComplete) {
          onTranscriptionComplete(result.text);
        }
      } else {
        const errorMsg = result.error || 'Transcription failed';
        console.error('[Speech] Transcription error:', errorMsg);
        setError(errorMsg);
        onError?.(errorMsg);
      }
    } catch (err) {
      const errorMsg = err instanceof Error ? err.message : 'Unknown transcription error';
      console.error('[Speech] Transcription exception:', err);
      setError(errorMsg);
      onError?.(errorMsg);
    } finally {
      setRecordingState('idle');
    }
  }, [language, onTranscriptionComplete, onError]);

  const startRecording = useCallback(async () => {
    setError(null);
    chunksRef.current = [];

    try {
      console.log('[Speech] Requesting microphone access...');
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      streamRef.current = stream;

      // Try to use webm/opus, fall back to default
      const mimeType = MediaRecorder.isTypeSupported('audio/webm;codecs=opus')
        ? 'audio/webm;codecs=opus'
        : MediaRecorder.isTypeSupported('audio/webm')
        ? 'audio/webm'
        : undefined;

      console.log('[Speech] Using MIME type:', mimeType || 'browser default');

      const mediaRecorder = new MediaRecorder(stream, mimeType ? { mimeType } : undefined);
      mediaRecorderRef.current = mediaRecorder;

      mediaRecorder.ondataavailable = (event) => {
        if (event.data.size > 0) {
          chunksRef.current.push(event.data);
        }
      };

      mediaRecorder.onstop = () => {
        console.log('[Speech] Recording stopped, processing audio...');
        stopMediaStream();

        if (chunksRef.current.length > 0) {
          const audioBlob = new Blob(chunksRef.current, {
            type: mimeType || 'audio/webm',
          });
          handleTranscription(audioBlob);
        } else {
          setError('No audio data recorded');
          setRecordingState('idle');
        }
      };

      mediaRecorder.onerror = (event) => {
        console.error('[Speech] MediaRecorder error:', event);
        setError('Recording error occurred');
        setRecordingState('idle');
        stopMediaStream();
      };

      mediaRecorder.start();
      setRecordingState('recording');
      console.log('[Speech] Recording started');

    } catch (err) {
      console.error('[Speech] Failed to start recording:', err);
      if (err instanceof DOMException) {
        if (err.name === 'NotAllowedError') {
          setError('Microphone permission denied');
        } else if (err.name === 'NotFoundError') {
          setError('No microphone found');
        } else {
          setError(`Microphone error: ${err.message}`);
        }
      } else {
        setError('Failed to start recording');
      }
      setRecordingState('idle');
      onError?.(error || 'Failed to start recording');
    }
  }, [handleTranscription, stopMediaStream, onError, error]);

  const stopRecording = useCallback(() => {
    if (mediaRecorderRef.current && mediaRecorderRef.current.state === 'recording') {
      console.log('[Speech] Stopping recording...');
      mediaRecorderRef.current.stop();
    }
  }, []);

  const toggleRecording = useCallback(() => {
    if (recordingState === 'idle') {
      startRecording();
    } else if (recordingState === 'recording') {
      stopRecording();
    }
    // Do nothing if transcribing
  }, [recordingState, startRecording, stopRecording]);

  // Cleanup on unmount
  useEffect(() => {
    return () => {
      if (mediaRecorderRef.current && mediaRecorderRef.current.state === 'recording') {
        mediaRecorderRef.current.stop();
      }
      stopMediaStream();
    };
  }, [stopMediaStream]);

  return {
    recordingState,
    toggleRecording,
    error,
    isSupported,
    lastTranscription,
  };
}
