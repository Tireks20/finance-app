import { useEffect, useRef } from 'react';
import { Chart as ChartJS, registerables } from 'chart.js';

ChartJS.register(...registerables);

/** Обгортка над Chart.js: type = doughnut | bar | line. */
export default function Chart({ type, data, options }) {
  const ref = useRef(null);
  useEffect(() => {
    const chart = new ChartJS(ref.current, { type, data, options: { responsive: true, ...options } });
    return () => chart.destroy();
  }, [type, JSON.stringify(data)]);
  return <div className="chartbox"><canvas ref={ref} /></div>;
}
