import React, { useMemo, useState, useEffect, useCallback } from 'react';
import * as Babel from '@babel/standalone';
import { Entity } from '../types';
import './DynamicRenderer.css';

interface DynamicRendererProps {
  jsx: string;
  css?: string;
  entities: Entity[];
  onError?: (error: Error) => void;
}

const DynamicRenderer: React.FC<DynamicRendererProps> = ({
  jsx,
  css,
  entities,
  onError,
}) => {
  const [error, setError] = useState<Error | null>(null);

  // Inject CSS when it changes
  useEffect(() => {
    if (css) {
      const style = document.createElement('style');
      style.textContent = css;
      document.head.appendChild(style);

      return () => {
        document.head.removeChild(style);
      };
    }
  }, [css]);

  // Transform and evaluate JSX
  const RenderedComponent = useMemo(() => {
    if (!jsx) return null;

    try {
      // Transform JSX to JavaScript using Babel
      const transformed = Babel.transform(jsx, {
        presets: ['react'],
        filename: 'dynamic.tsx',
      });

      if (!transformed.code) {
        throw new Error('Babel transformation returned empty code');
      }

      // Wrap the code to return the JSX expression
      // The transformed code should be a React element expression
      const wrappedCode = `
        return (function(React, useState, useEffect, useMemo, useCallback, useRef, entities) {
          return ${transformed.code};
        })(React, useState, useEffect, useMemo, useCallback, useRef, entities);
      `;

      // Create a function that returns the component
      const componentFn = new Function(
        'React',
        'useState',
        'useEffect',
        'useMemo',
        'useCallback',
        'useRef',
        'entities',
        wrappedCode
      );

      // Execute and get the element
      const element = componentFn(
        React,
        useState,
        useEffect,
        useMemo,
        useCallback,
        React.useRef,
        entities
      );

      setError(null);
      return element;
    } catch (e) {
      const err = e instanceof Error ? e : new Error(String(e));
      setError(err);
      onError?.(err);
      return null;
    }
  }, [jsx, entities, onError]);

  if (error) {
    return (
      <div className="dynamic-renderer-error">
        <h3>Rendering Error</h3>
        <pre>{error.message}</pre>
        <details>
          <summary>JSX Code</summary>
          <pre className="jsx-code">{jsx}</pre>
        </details>
      </div>
    );
  }

  if (!RenderedComponent) {
    return (
      <div className="dynamic-renderer-empty">
        No component to render
      </div>
    );
  }

  return (
    <div className="dynamic-renderer">
      {RenderedComponent}
    </div>
  );
};

export default DynamicRenderer;
