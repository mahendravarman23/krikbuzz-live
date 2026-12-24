import { BrowserRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import { LiveConnectionProvider } from './context/LiveConnectionContext';
import { MainLayout } from './layouts/MainLayout';
import { LoginPage } from './pages/LoginPage';
import { MatchCentrePage } from './pages/MatchCentrePage';
import { SignupPage } from './pages/SignupPage';

export function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <LiveConnectionProvider>
          <MainLayout>
            <Routes>
              <Route path="/" element={<MatchCentrePage />} />
              <Route path="/login" element={<LoginPage />} />
              <Route path="/signup" element={<SignupPage />} />
            </Routes>
          </MainLayout>
        </LiveConnectionProvider>
      </AuthProvider>
    </BrowserRouter>
  );
}

export default App;
