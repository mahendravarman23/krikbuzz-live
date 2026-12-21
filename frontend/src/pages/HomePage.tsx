import { HealthStatusCard } from '../components/HealthStatusCard';
import { useHealthCheck } from '../hooks/useHealthCheck';

export function HomePage() {
  const { status, backendLabel, errorMessage, retry } = useHealthCheck();

  return (
    <div className="space-y-8">
      <div className="space-y-3">
        <h1 className="text-3xl font-extrabold tracking-tight text-white sm:text-4xl">
          Krikbuzz Live
        </h1>
        <p className="max-w-2xl text-base text-slate-300">
          AI-powered real-time cricket match centre. Phase 1 foundation is active,
          verifying live connectivity with the Spring Boot backend.
        </p>
      </div>

      <HealthStatusCard
        status={status}
        backendLabel={backendLabel}
        errorMessage={errorMessage}
        onRetry={retry}
      />
    </div>
  );
}
