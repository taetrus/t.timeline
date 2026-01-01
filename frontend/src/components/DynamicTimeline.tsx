import { useState, useCallback } from 'react';
import { Entity } from '../types';
import { api } from '../api';
import DynamicRenderer from './DynamicRenderer';
import TimelineGraph from './TimelineGraph';
import './DynamicTimeline.css';

interface DynamicTimelineProps {
  entities: Entity[];
}

interface GeneratedUI {
  jsx: string;
  css?: string;
  prompt: string;
}

const DynamicTimeline: React.FC<DynamicTimelineProps> = ({ entities }) => {
  const [mode, setMode] = useState<'static' | 'dynamic'>('static');
  const [generatedUI, setGeneratedUI] = useState<GeneratedUI | null>(null);
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [prompt, setPrompt] = useState('');

  const handleGenerateUI = useCallback(async () => {
    if (!prompt.trim()) return;

    setIsLoading(true);
    setError(null);

    try {
      const response = await api.generateUI(prompt);

      // Extract JSX from the response
      // The AI might return the JSX wrapped in markdown code blocks
      let jsx = response;

      // Try to extract JSX from markdown code blocks
      const jsxMatch = jsx.match(/```(?:jsx|tsx|javascript|js)?\s*([\s\S]*?)```/);
      if (jsxMatch) {
        jsx = jsxMatch[1].trim();
      }

      // Also try to extract from plain code if it looks like JSX
      if (!jsx.startsWith('<') && !jsx.startsWith('(')) {
        // Look for JSX-like content
        const jsxStartMatch = jsx.match(/(<[A-Za-z][\s\S]*)/);
        if (jsxStartMatch) {
          jsx = jsxStartMatch[1];
        }
      }

      setGeneratedUI({
        jsx,
        prompt,
      });
      setMode('dynamic');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to generate UI');
    } finally {
      setIsLoading(false);
    }
  }, [prompt]);

  const handleResetToStatic = useCallback(() => {
    setMode('static');
    setGeneratedUI(null);
    setError(null);
  }, []);

  const handleRenderError = useCallback((err: Error) => {
    setError(`Render error: ${err.message}`);
  }, []);

  return (
    <div className="dynamic-timeline">
      {/* UI Generation Controls */}
      <div className="ui-generation-panel">
        <div className="generation-header">
          <h3>AI-Generated UI</h3>
          <div className="mode-toggle">
            <button
              className={mode === 'static' ? 'active' : ''}
              onClick={handleResetToStatic}
            >
              Static
            </button>
            <button
              className={mode === 'dynamic' ? 'active' : ''}
              onClick={() => generatedUI && setMode('dynamic')}
              disabled={!generatedUI}
            >
              Dynamic
            </button>
          </div>
        </div>

        <div className="generation-form">
          <input
            type="text"
            value={prompt}
            onChange={(e) => setPrompt(e.target.value)}
            placeholder="Describe the timeline visualization you want..."
            onKeyDown={(e) => e.key === 'Enter' && handleGenerateUI()}
            disabled={isLoading}
          />
          <button onClick={handleGenerateUI} disabled={isLoading || !prompt.trim()}>
            {isLoading ? 'Generating...' : 'Generate'}
          </button>
        </div>

        {error && (
          <div className="generation-error">
            {error}
          </div>
        )}

        {generatedUI && mode === 'dynamic' && (
          <div className="generation-info">
            <span>Prompt: "{generatedUI.prompt}"</span>
          </div>
        )}
      </div>

      {/* Timeline Visualization */}
      <div className="timeline-container">
        {mode === 'static' ? (
          <TimelineGraph entities={entities} />
        ) : generatedUI ? (
          <DynamicRenderer
            jsx={generatedUI.jsx}
            css={generatedUI.css}
            entities={entities}
            onError={handleRenderError}
          />
        ) : (
          <div className="no-dynamic-ui">
            Enter a prompt above to generate a custom visualization
          </div>
        )}
      </div>
    </div>
  );
};

export default DynamicTimeline;
