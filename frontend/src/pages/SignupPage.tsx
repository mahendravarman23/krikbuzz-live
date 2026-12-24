import { Eye, EyeOff, UserPlus } from 'lucide-react';
import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export function SignupPage() {
  const navigate = useNavigate();
  const { signup } = useAuth();

  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  useEffect(() => {
    document.title = 'Create account — Krikbuzz Live';
  }, []);

  function validate(): string | null {
    if (!name.trim()) {
      return 'Name is required.';
    }
    const trimmedEmail = email.trim();
    if (!trimmedEmail || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(trimmedEmail)) {
      return 'Please enter a valid email address.';
    }
    if (password.length < 8) {
      return 'Password must be at least 8 characters long.';
    }
    const byteLength = new TextEncoder().encode(password).length;
    if (byteLength > 72) {
      return 'Password must not exceed 72 UTF-8 bytes.';
    }
    return null;
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const validationError = validate();
    if (validationError) {
      setError(validationError);
      return;
    }

    setError(null);
    setIsSubmitting(true);
    try {
      await signup({
        name: name.trim(),
        email: email.trim(),
        password,
      });
      setPassword('');
      navigate('/');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to create account.');
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <div className="mx-auto w-full max-w-md rounded-2xl border border-[#DCE2D8] bg-white p-6 shadow-sm sm:p-8">
      <div className="mb-6">
        <h1 className="text-2xl font-bold text-[#17221C]">Create account</h1>
        <p className="mt-1 text-sm text-[#5A6B61]">
          Join Krikbuzz Live as a cricket fan.
        </p>
      </div>

      {error && (
        <div
          role="alert"
          className="mb-4 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm font-medium text-rose-800"
        >
          {error}
        </div>
      )}

      <form onSubmit={handleSubmit} noValidate className="space-y-4">
        <div>
          <label
            htmlFor="signup-name"
            className="block text-sm font-semibold text-[#17221C]"
          >
            Full name
          </label>
          <input
            id="signup-name"
            type="text"
            autoComplete="name"
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="Cricket Fan"
            className="mt-1.5 w-full rounded-xl border border-[#DCE2D8] bg-[#FAFBFA] px-3.5 py-2.5 text-sm text-[#17221C] placeholder-[#6B7B72] focus:border-[#155F43] focus:bg-white focus:outline-none focus:ring-1 focus:ring-[#155F43]"
          />
        </div>

        <div>
          <label
            htmlFor="signup-email"
            className="block text-sm font-semibold text-[#17221C]"
          >
            Email address
          </label>
          <input
            id="signup-email"
            type="email"
            autoComplete="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            placeholder="fan@example.com"
            className="mt-1.5 w-full rounded-xl border border-[#DCE2D8] bg-[#FAFBFA] px-3.5 py-2.5 text-sm text-[#17221C] placeholder-[#6B7B72] focus:border-[#155F43] focus:bg-white focus:outline-none focus:ring-1 focus:ring-[#155F43]"
          />
        </div>

        <div>
          <label
            htmlFor="signup-password"
            className="block text-sm font-semibold text-[#17221C]"
          >
            Password
          </label>
          <div className="relative mt-1.5">
            <input
              id="signup-password"
              type={showPassword ? 'text' : 'password'}
              autoComplete="new-password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Minimum 8 characters"
              className="w-full rounded-xl border border-[#DCE2D8] bg-[#FAFBFA] px-3.5 py-2.5 pr-10 text-sm text-[#17221C] placeholder-[#6B7B72] focus:border-[#155F43] focus:bg-white focus:outline-none focus:ring-1 focus:ring-[#155F43]"
            />
            <button
              type="button"
              onClick={() => setShowPassword((prev) => !prev)}
              aria-label={showPassword ? 'Hide password' : 'Show password'}
              className="absolute inset-y-0 right-0 flex items-center px-3 text-[#5A6B61] hover:text-[#17221C]"
            >
              {showPassword ? (
                <EyeOff className="h-4 w-4" aria-hidden="true" />
              ) : (
                <Eye className="h-4 w-4" aria-hidden="true" />
              )}
            </button>
          </div>
          <p className="mt-1 text-xs text-[#5A6B61]">
            8 to 72 bytes.
          </p>
        </div>

        <button
          type="submit"
          disabled={isSubmitting}
          className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-[#155F43] px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-[#114D36] focus:outline-none focus:ring-2 focus:ring-[#155F43] focus:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-60"
        >
          <UserPlus className="h-4 w-4" aria-hidden="true" />
          <span>{isSubmitting ? 'Creating account...' : 'Create account'}</span>
        </button>
      </form>

      <p className="mt-6 text-center text-sm text-[#5A6B61]">
        Already have an account?{' '}
        <Link to="/login" className="font-semibold text-[#155F43] hover:underline">
          Sign in
        </Link>
      </p>
    </div>
  );
}
